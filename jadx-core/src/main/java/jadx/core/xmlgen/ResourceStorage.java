package jadx.core.xmlgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import jadx.api.security.IJadxSecurity;
import jadx.core.xmlgen.entry.ResourceEntry;

public class ResourceStorage {
	private static final Comparator<ResourceEntry> RES_ENTRY_NAME_COMPARATOR = Comparator
			.comparing(ResourceEntry::getConfig)
			.thenComparing(ResourceEntry::getTypeName)
			.thenComparing(ResourceEntry::getKeyName);

	private final List<ResourceEntry> list = new ArrayList<>();
	private final IJadxSecurity security;

	private String appPackage;

	/**
	 * Names in one config and type must be unique
	 */
	private final Map<ResourceEntry, ResourceEntry> uniqNameEntries = new TreeMap<>(RES_ENTRY_NAME_COMPARATOR);

	/**
	 * Preserve same name for same id across different configs
	 */
	private final Map<Integer, String> renames = new HashMap<>();

	/**
	 * Map Android staged resource IDs to finalized resource IDs
	 */
	private final Map<Integer, Integer> stagedAliases = new HashMap<>();

	public ResourceStorage(IJadxSecurity security) {
		this.security = security;
	}

	public void add(ResourceEntry resEntry) {
		list.add(resEntry);
		uniqNameEntries.put(resEntry, resEntry);
	}

	public void replace(ResourceEntry prevResEntry, ResourceEntry newResEntry) {
		int idx = list.indexOf(prevResEntry);
		if (idx != -1) {
			list.set(idx, newResEntry);
		}
		// don't remove from unique names so old name stays occupied
	}

	public void addRename(ResourceEntry entry) {
		addRename(entry.getId(), entry.getKeyName());
	}

	public void addRename(int id, String keyName) {
		renames.put(id, keyName);
	}

	public String getRename(int id) {
		return renames.get(id);
	}

	public void addStagedAlias(int stagedResId, int finalizedResId) {
		stagedAliases.put(stagedResId, finalizedResId);
	}

	public int getFinalizedResId(int stagedResId) {
		Integer next = stagedAliases.get(stagedResId);
		if (next == null) {
			return stagedResId;
		}
		int current = next;
		int hops = 0;
		while (hops < stagedAliases.size()) {
			next = stagedAliases.get(current);
			if (next == null) {
				return current;
			}
			current = next;
			hops++;
		}
		return current;
	}

	public ResourceEntry searchEntryWithSameName(ResourceEntry resourceEntry) {
		return uniqNameEntries.get(resourceEntry);
	}

	public void finish() {
		list.sort(Comparator.comparingInt(ResourceEntry::getId));
		uniqNameEntries.clear();
		renames.clear();
	}

	public int size() {
		return list.size();
	}

	public Iterable<ResourceEntry> getResources() {
		return list;
	}

	public String getAppPackage() {
		return appPackage;
	}

	public void setAppPackage(String appPackage) {
		this.appPackage = security.verifyAppPackage(appPackage);
	}

	public Map<Integer, String> getResourcesNames() {
		Map<Integer, String> map = new HashMap<>();
		for (ResourceEntry entry : list) {
			map.put(entry.getId(), entry.getTypeName() + '/' + entry.getKeyName());
		}
		for (Integer stagedId : stagedAliases.keySet()) {
			String finalizedName = map.get(getFinalizedResId(stagedId));
			if (finalizedName != null) {
				map.putIfAbsent(stagedId, finalizedName);
			}
		}
		return map;
	}
}
