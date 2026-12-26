package dev.echodebug;

import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;

public class EchoDebug extends Module {
    private final SettingGroup sgScan = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Render");

    private final Setting<Integer> maxY = sgScan.add(new IntSetting.Builder()
        .name("max-y").description("Highest Y level to scan.")
        .defaultValue(0).range(-64, 320).sliderRange(-64, 128).build());

    private final Setting<Integer> threshold = sgScan.add(new IntSetting.Builder()
        .name("threshold").description("Score needed before a chunk is marked.")
        .defaultValue(9).min(1).sliderMax(40).build());

    private final Setting<Integer> perTick = sgScan.add(new IntSetting.Builder()
        .name("chunks-per-tick").description("Higher finds faster but costs FPS.")
        .defaultValue(2).range(1, 16).sliderRange(1, 8).build());

    private final Setting<List<String>> manMadeIds = sgScan.add(new StringListSetting.Builder()
        .name("man-made-blocks").description("Block ids (no namespace) that count as player activity.")
        .defaultValue("crafting_table", "furnace", "blast_furnace", "hopper", "enchanting_table",
            "anvil", "beacon", "ender_chest", "repeater", "comparator", "piston", "sticky_piston",
            "observer", "redstone_wire")
        .build());

    private final Setting<SettingColor> color = sgRender.add(new ColorSetting.Builder()
        .name("color").description("Beam color.")
        .defaultValue(new SettingColor(0, 220, 255, 180)).build());

    private final Setting<Integer> width = sgRender.add(new IntSetting.Builder()
        .name("width").description("Beam width in blocks. 16 covers the whole chunk.")
        .defaultValue(4).range(1, 16).sliderRange(1, 16).build());

    private final Setting<Integer> height = sgRender.add(new IntSetting.Builder()
        .name("height").description("Beam height in blocks, from the bottom of the world.")
        .defaultValue(128).range(8, 384).sliderRange(8, 384).build());

    private final Setting<Integer> rings = sgRender.add(new IntSetting.Builder()
        .name("echo-rings").description("Rings rising up each beam.")
        .defaultValue(4).range(0, 12).sliderRange(0, 8).build());

    private final Map<Long, Hit> hits = new HashMap<>();
    private final ArrayDeque<int[]> queue = new ArrayDeque<>();
    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private final BlockPos.Mutable side = new BlockPos.Mutable();
    private World lastLevel;

    private record Hit(int x, int z, int score) {}

    public EchoDebug() {
        super(Categories.Render, "echo-debug", "Beams chunks that show signs of a base.");
    }

    @Override
    public void onActivate() {
        reset();
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        reset();
    }

    private void reset() {
        hits.clear();
        queue.clear();
        lastLevel = null;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) return;

        // Coordinates from another dimension are meaningless here.
        if (mc.world != lastLevel) {
            reset();
            lastLevel = mc.world;
        }

        // Refill: rescanning matters because light and blocks can arrive or change later.
        if (queue.isEmpty()) {
            for (Chunk chunk : Utils.chunks(true)) {
                queue.add(new int[]{chunk.getPos().x, chunk.getPos().z});
            }
        }

        for (int i = 0; i < perTick.get() && !queue.isEmpty(); i++) {
            int[] next = queue.poll();
            if (!neighboursLoaded(next[0], next[1])) continue;
            scan(mc.world.getChunk(next[0], next[1]));
        }
    }

    private boolean neighboursLoaded(int x, int z) {
        var source = mc.world.getChunkManager();
        return source.isChunkLoaded(x, z) && source.isChunkLoaded(x + 1, z) && source.isChunkLoaded(x - 1, z)
            && source.isChunkLoaded(x, z + 1) && source.isChunkLoaded(x, z - 1);
    }

    private void scan(WorldChunk chunk) {
        int orphans = 0, rotated = 0, manMade = 0, storage = 0;
        Set<String> ids = new HashSet<>(manMadeIds.get());

        int minX = chunk.getPos().getStartX();
        int minZ = chunk.getPos().getStartZ();
        int minY = mc.world.getBottomY();
        int topY = Math.min(maxY.get(), minY + mc.world.getHeight() - 1);

        for (int y = minY; y <= topY; y++) {
            for (int x = minX; x < minX + 16; x++) {
                for (int z = minZ; z < minZ + 16; z++) {
                    pos.set(x, y, z);
                    BlockState state = chunk.getBlockState(pos);

                    int light = mc.world.getLightLevel(LightType.BLOCK, pos);
                    if (light > 0 && Heuristics.isOrphanLight(light, state.getLuminance(), brightestNeighbour(light))) orphans++;

                    if (state.isAir()) continue;
                    String id = Registries.BLOCK.getId(state.getBlock()).getPath();
                    if (id.equals("deepslate")
                        && state.contains(Properties.AXIS) && state.get(Properties.AXIS) != Direction.Axis.Y) rotated++;
                    if (ids.contains(id)) manMade++;
                }
            }
        }

        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (be.getPos().getY() > topY) continue;
            if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity
                || be instanceof ShulkerBoxBlockEntity || be instanceof HopperBlockEntity) storage++;
        }

        int score = Heuristics.score(orphans, rotated, manMade, storage);
        if (score < threshold.get()) return;

        int cx = chunk.getPos().x;
        int cz = chunk.getPos().z;
        long key = ChunkPos.toLong(cx, cz);
        Hit old = hits.get(key);
        // Keep the best score seen: the server may hide blocks again once you move away.
        if (old == null || score > old.score()) hits.put(key, new Hit(cx, cz, score));
        if (old == null) info("Echo at %d, %d (score %d: light %d, deepslate %d, blocks %d, storage %d)",
            minX + 8, minZ + 8, score, orphans, rotated, manMade, storage);
    }

    /** Stops early once a brighter neighbour is found, which is the common case. */
    private int brightestNeighbour(int light) {
        int best = 0;
        for (Direction dir : Direction.values()) {
            side.set(pos, dir);
            best = Math.max(best, mc.world.getLightLevel(LightType.BLOCK, side));
            if (best > light) break;
        }
        return best;
    }

    @EventHandler
    private void onRender3d(Render3DEvent event) {
        if (mc.world == null || mc.world != lastLevel) return;

        double bottom = mc.world.getBottomY();
        double top = bottom + Math.min(height.get(), mc.world.getHeight());
        double phase = (System.currentTimeMillis() % 4000L) / 4000.0;

        for (Hit hit : hits.values()) {
            // Centred in the chunk.
            double inset = (16 - width.get()) / 2.0;
            double x1 = hit.x() * 16.0 + inset, z1 = hit.z() * 16.0 + inset;
            double x2 = x1 + width.get(), z2 = z1 + width.get();

            SettingColor fill = color.get();
            Color line = new Color(fill.r, fill.g, fill.b, 255);

            event.renderer.box(x1, bottom, z1, x2, top, z2, fill, line, ShapeMode.Both, 0);

            for (int i = 0; i < rings.get(); i++) {
                double t = (phase + (double) i / rings.get()) % 1.0;
                double y = bottom + t * (top - bottom);
                double grow = 0.5 + 0.5 * Math.sin(t * Math.PI * 6);
                event.renderer.box(x1 - grow, y, z1 - grow, x2 + grow, y + 0.4, z2 + grow, fill, line, ShapeMode.Both, 0);
            }
        }
    }

    @Override
    public String getInfoString() {
        return Integer.toString(hits.size());
    }
}
