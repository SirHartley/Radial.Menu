package radialmenu.bar;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PersistentUIDataAPI.AbilitySlotAPI;
import com.fs.starfarer.api.characters.AbilityPlugin;

import static radialmenu.bar.AbilityBarMemory.SETS;
import static radialmenu.bar.AbilityBarMemory.SLOTS;

public final class AbilityBarWatcher implements EveryFrameScript {

    private final Set<String> owned = new HashSet<>();
    private final String[][] abilityIds = new String[SETS][SLOTS];
    private final String[][] hyperIds = new String[SETS][SLOTS];

    public AbilityBarWatcher() {
        snapshot(AbilityBarMemory.sets(Global.getSector().getUIData().getAbilitySlotsAPI()),
                Global.getSector().getPlayerFleet().getAbilities());
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    // no callback fires when the fleet gains an ability; vanilla's bar panel polls granted abilities the same way
    @Override
    public void advance(float amount) {
        Map<String, AbilityPlugin> abilities = Global.getSector().getPlayerFleet().getAbilities();
        if (abilities.size() == owned.size() && owned.containsAll(abilities.keySet())) return;
        List<List<AbilitySlotAPI>> sets = AbilityBarMemory.sets(Global.getSector().getUIData().getAbilitySlotsAPI());
        for (String id : abilities.keySet()) {
            if (!owned.contains(id) && kept(sets, id)) removeCopies(sets, id, abilities);
        }
        snapshot(sets, abilities);
    }

    // a slot that held the id while the fleet lacked it was kept for it
    private boolean kept(List<List<AbilitySlotAPI>> sets, String id) {
        for (int s = 0; s < SETS; s++) {
            for (int i = 0; i < SLOTS; i++) {
                AbilitySlotAPI slot = sets.get(s).get(i);
                if (id.equals(abilityIds[s][i]) && id.equals(slot.getAbilityId())) return true;
                if (id.equals(hyperIds[s][i]) && id.equals(slot.getInHyperAbilityId())) return true;
            }
        }
        return false;
    }

    // AddAbility and the tutorial place a gained ability again even when a slot already holds it
    private void removeCopies(List<List<AbilitySlotAPI>> sets, String id, Map<String, AbilityPlugin> abilities) {
        for (int s = 0; s < SETS; s++) {
            for (int i = 0; i < SLOTS; i++) {
                AbilitySlotAPI slot = sets.get(s).get(i);
                if (id.equals(slot.getAbilityId()) && !id.equals(abilityIds[s][i])) {
                    slot.setAbilityId(restorable(sets, abilityIds[s][i], abilities));
                }
                if (id.equals(slot.getInHyperAbilityId()) && !id.equals(hyperIds[s][i])) {
                    slot.setInHyperAbilityId(restorable(sets, hyperIds[s][i], abilities));
                }
            }
        }
    }

    // only a kept id comes back; the player may have moved an owned one since the snapshot
    private static String restorable(List<List<AbilitySlotAPI>> sets, String id, Map<String, AbilityPlugin> abilities) {
        if (id == null || abilities.containsKey(id)) return null;
        for (List<AbilitySlotAPI> set : sets) {
            for (AbilitySlotAPI slot : set) {
                if (id.equals(slot.getAbilityId()) || id.equals(slot.getInHyperAbilityId())) return null;
            }
        }
        return id;
    }

    private void snapshot(List<List<AbilitySlotAPI>> sets, Map<String, AbilityPlugin> abilities) {
        owned.clear();
        owned.addAll(abilities.keySet());
        for (int s = 0; s < SETS; s++) {
            for (int i = 0; i < SLOTS; i++) {
                AbilitySlotAPI slot = sets.get(s).get(i);
                abilityIds[s][i] = slot.getAbilityId();
                hyperIds[s][i] = slot.getInHyperAbilityId();
            }
        }
    }
}
