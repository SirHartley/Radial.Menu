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

    // keeps the snapshot fresh enough to tell a slot written over from one the player changed
    private static final long REFRESH_NANOS = 1_000_000_000L;

    private final Set<String> owned = new HashSet<>();
    private final String[][] abilityIds = new String[SETS][SLOTS];
    private final String[][] hyperIds = new String[SETS][SLOTS];
    private long refreshed;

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
        boolean changed = abilities.size() != owned.size() || !owned.containsAll(abilities.keySet());
        if (!changed && System.nanoTime() - refreshed < REFRESH_NANOS) return;
        List<List<AbilitySlotAPI>> sets = AbilityBarMemory.sets(Global.getSector().getUIData().getAbilitySlotsAPI());
        if (changed) {
            for (String id : abilities.keySet()) {
                if (!owned.contains(id) && kept(sets, id)) removeCopies(sets, id);
            }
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
    private void removeCopies(List<List<AbilitySlotAPI>> sets, String id) {
        for (int s = 0; s < SETS; s++) {
            for (int i = 0; i < SLOTS; i++) {
                AbilitySlotAPI slot = sets.get(s).get(i);
                if (id.equals(slot.getAbilityId()) && !id.equals(abilityIds[s][i])) {
                    slot.setAbilityId(restorable(sets, abilityIds[s][i], false));
                }
                if (id.equals(slot.getInHyperAbilityId()) && !id.equals(hyperIds[s][i])) {
                    slot.setInHyperAbilityId(restorable(sets, hyperIds[s][i], true));
                }
            }
        }
    }

    // the snapshot is at most REFRESH_NANOS old, so an id no slot of that kind holds was written over, not moved
    private static String restorable(List<List<AbilitySlotAPI>> sets, String id, boolean hyper) {
        if (id == null) return null;
        for (List<AbilitySlotAPI> set : sets) {
            for (AbilitySlotAPI slot : set) {
                if (id.equals(hyper ? slot.getInHyperAbilityId() : slot.getAbilityId())) return null;
            }
        }
        return id;
    }

    private void snapshot(List<List<AbilitySlotAPI>> sets, Map<String, AbilityPlugin> abilities) {
        refreshed = System.nanoTime();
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
