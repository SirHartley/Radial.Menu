package radialmenu;

import java.util.List;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import radialmenu.bar.AbilityBarMemory;
import radialmenu.bar.AbilityBarWatcher;
import radialmenu.config.PlayerSettings;
import radialmenu.config.RadialMenuConfig;
import radialmenu.config.Setting;
import radialmenu.layout.RadialLayout;
import radialmenu.wheel.CampaignRadialMenu;

public final class RadialMenuModPlugin extends BaseModPlugin {
    public static final String MOD_ID = "radial_menu";

    private RadialLayout layout;
    private AbilityBarMemory abilityBar;

    @Override
    public void onApplicationLoad() throws Exception {
        RadialMenuConfig config;
        try {
            config = RadialMenuConfig.fromJSON(
                    Global.getSettings().loadJSON(RadialMenuConfig.PATH, MOD_ID));
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot load " + RadialMenuConfig.PATH, failure);
        }
        List<String> defaults = config.abilityIds();
        layout = RadialLayout.load(defaults);
        for (String icon : RadialLayout.modIcons()) Global.getSettings().loadTexture(icon);
        PlayerSettings.install(() -> layout.reset(defaults));
        abilityBar = AbilityBarMemory.load();
    }

    // vanilla has filled the bar and the tutorial cleared it; the watcher's baseline must predate other mods' onGameLoad
    @Override
    public void onNewGameAfterTimePass() {
        PlayerSettings.reload();
        if (PlayerSettings.enabled(Setting.CARRY_ABILITY_BAR)) abilityBar.apply();
        Global.getSector().addTransientScript(new AbilityBarWatcher());
    }

    @Override
    public void onGameLoad(boolean newGame) {
        // luna skips settings listeners during new-game setup
        PlayerSettings.reload();
        SectorAPI sector = Global.getSector();
        ListenerManagerAPI listeners = sector.getListenerManager();
        listeners.removeListenerOfClass(CampaignRadialMenu.class);
        listeners.addListener(new CampaignRadialMenu(layout), true);
        if (!newGame && PlayerSettings.enabled(Setting.CARRY_ABILITY_BAR)) abilityBar.record();
        if (!sector.hasTransientScript(AbilityBarWatcher.class)) sector.addTransientScript(new AbilityBarWatcher());
    }

    // the save right after a new game would record other mods' first placements before the watcher cleans them
    @Override
    public void beforeGameSave() {
        if (!Global.getSettings().isGeneratingNewGame() && PlayerSettings.enabled(Setting.CARRY_ABILITY_BAR)) {
            abilityBar.record();
        }
    }
}
