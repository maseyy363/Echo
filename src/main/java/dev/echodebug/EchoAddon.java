package dev.echodebug;

import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Modules;

public class EchoAddon extends MeteorAddon {
    @Override
    public void onInitialize() {
        Modules.get().add(new EchoDebug());
    }

    @Override
    public String getPackage() {
        return "dev.echodebug";
    }
}
