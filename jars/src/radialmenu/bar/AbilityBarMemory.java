package radialmenu.bar;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.PersistentUIDataAPI.AbilitySlotAPI;
import com.fs.starfarer.api.campaign.PersistentUIDataAPI.AbilitySlotsAPI;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class AbilityBarMemory {

    // vanilla's bar is a fixed 5 by 10 array (CampaignUIPersistentData.AbilitySlots)
    static final int SETS = 5;
    static final int SLOTS = 10;
    private static final String FILE = "radial_menu_ability_bar.json";

    private final String[][] abilityIds = new String[SETS][SLOTS];
    private final String[][] hyperIds = new String[SETS][SLOTS];
    private final Set<String> owned = new LinkedHashSet<>();
    private boolean locked;
    private boolean recorded;

    private AbilityBarMemory() {
    }

    // shared across saves in the common folder like the wheel layout; an unreadable file leaves nothing recorded
    public static AbilityBarMemory load() {
        try {
            if (Global.getSettings().fileExistsInCommon(FILE)) {
                return fromJSON(Global.getSettings().readJSONFromCommon(FILE, true));
            }
        } catch (IOException | JSONException | RuntimeException e) {
            Global.getLogger(AbilityBarMemory.class).warn("Could not read " + FILE + "; new games keep the vanilla ability bar", e);
        }
        return new AbilityBarMemory();
    }

    private static AbilityBarMemory fromJSON(JSONObject json) throws JSONException {
        AbilityBarMemory memory = new AbilityBarMemory();
        JSONArray sets = json.getJSONArray("sets");
        for (int s = 0; s < SETS && s < sets.length(); s++) {
            JSONArray slots = sets.getJSONArray(s);
            for (int i = 0; i < SLOTS && i < slots.length(); i++) {
                JSONObject slot = slots.getJSONObject(i);
                memory.abilityIds[s][i] = slot.has("ability") ? slot.getString("ability") : null;
                memory.hyperIds[s][i] = slot.has("hyper") ? slot.getString("hyper") : null;
            }
        }
        JSONArray owned = json.getJSONArray("owned");
        for (int i = 0; i < owned.length(); i++) memory.owned.add(owned.getString(i));
        memory.locked = json.getBoolean("locked");
        memory.recorded = true;
        return memory;
    }

    // a slot whose ability has no spec (its mod is off) keeps that id while the slot stays empty
    public void record() {
        AbilitySlotsAPI bar = Global.getSector().getUIData().getAbilitySlotsAPI();
        List<List<AbilitySlotAPI>> sets = sets(bar);
        for (int s = 0; s < SETS; s++) {
            for (int i = 0; i < SLOTS; i++) {
                AbilitySlotAPI slot = sets.get(s).get(i);
                abilityIds[s][i] = keepMissing(slot.getAbilityId(), abilityIds[s][i]);
                hyperIds[s][i] = keepMissing(slot.getInHyperAbilityId(), hyperIds[s][i]);
            }
        }
        owned.clear();
        owned.addAll(Global.getSector().getPlayerFleet().getAbilities().keySet());
        locked = bar.isLocked();
        recorded = true;
        save();
    }

    private static String keepMissing(String current, String previous) {
        return current == null && previous != null && !hasSpec(previous) ? previous : current;
    }

    private void save() {
        try {
            Global.getSettings().writeJSONToCommon(FILE, toJSON(), true);
        } catch (IOException | JSONException e) {
            Global.getLogger(AbilityBarMemory.class).warn("Could not save " + FILE, e);
        }
    }

    private JSONObject toJSON() throws JSONException {
        JSONArray sets = new JSONArray();
        for (int s = 0; s < SETS; s++) {
            JSONArray slots = new JSONArray();
            for (int i = 0; i < SLOTS; i++) {
                JSONObject slot = new JSONObject();
                if (abilityIds[s][i] != null) slot.put("ability", abilityIds[s][i]);
                if (hyperIds[s][i] != null) slot.put("hyper", hyperIds[s][i]);
                slots.put(slot);
            }
            sets.put(slots);
        }
        JSONObject json = new JSONObject();
        json.put("sets", sets);
        json.put("owned", new JSONArray(owned));
        json.put("locked", locked);
        return json;
    }

    // ids the fleet lacks stay in their slots, drawn empty, so the ability lands there when gained
    public void apply() {
        if (!recorded) return;
        AbilitySlotsAPI bar = Global.getSector().getUIData().getAbilitySlotsAPI();
        List<List<AbilitySlotAPI>> sets = sets(bar);
        Set<String> placed = new HashSet<>();
        for (int s = 0; s < SETS; s++) {
            for (int i = 0; i < SLOTS; i++) {
                AbilitySlotAPI slot = sets.get(s).get(i);
                slot.setAbilityId(loaded(abilityIds[s][i], placed));
                slot.setInHyperAbilityId(loaded(hyperIds[s][i], placed));
            }
        }
        // abilities the recorded fleet had but kept off its bar stay off
        for (String id : Global.getSector().getPlayerFleet().getAbilities().keySet()) {
            if (!placed.contains(id) && !owned.contains(id)) placeInFirstFree(sets, id);
        }
        bar.setLocked(locked);
    }

    private static String loaded(String id, Set<String> placed) {
        if (id == null || !hasSpec(id)) return null;
        placed.add(id);
        return id;
    }

    // AddAbility's order: the first slot with no id, set 1 first
    private static void placeInFirstFree(List<List<AbilitySlotAPI>> sets, String id) {
        for (List<AbilitySlotAPI> set : sets) {
            for (AbilitySlotAPI slot : set) {
                if (slot.getAbilityId() == null) {
                    slot.setAbilityId(id);
                    return;
                }
            }
        }
    }

    private static boolean hasSpec(String id) {
        return Global.getSettings().getAbilitySpec(id) != null;
    }

    // the api reaches only the selected set; the copied lists hold the live slots
    static List<List<AbilitySlotAPI>> sets(AbilitySlotsAPI bar) {
        int selected = bar.getCurrBarIndex();
        List<List<AbilitySlotAPI>> sets = new ArrayList<>();
        for (int s = 0; s < SETS; s++) {
            bar.setCurrBarIndex(s);
            sets.add(bar.getCurrSlotsCopy());
        }
        bar.setCurrBarIndex(selected);
        return sets;
    }
}
