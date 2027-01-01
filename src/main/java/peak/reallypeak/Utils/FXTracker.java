package peak.reallypeak.Utils;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.fx.IFXEffectExecutor;

public class FXTracker {


    public static final Table<Integer, String, FXRuntime> fxRuntimeTable   = HashBasedTable.create();
    public static final Table<Integer, String, IFXEffectExecutor>  ifxExecutorTable = HashBasedTable.create();


    public static void putRuntime(int entityId, String key, FXRuntime runtime) {
        if (runtime == null) return;
        FXRuntime old = fxRuntimeTable.put(entityId, key, runtime);
        if (old != null && old != runtime) old.destroy(true);
    }


    public static void destroyRuntime(int entityId, String key, boolean forced) {
        FXRuntime old = fxRuntimeTable.remove(entityId, key);
        if (old != null) old.destroy(forced);
    }

    public static FXRuntime getRuntime(int entityId, String key) {
        return fxRuntimeTable.get(entityId, key);
    }

    public static boolean hasRuntime(int entityId, String key) {
        return fxRuntimeTable.contains(entityId, key);
    }

    public static void putFXExec(int entityId, String key, IFXEffectExecutor exec) {
        // put only if absent
        if (!ifxExecutorTable.contains(entityId, key)) {
            ifxExecutorTable.put(entityId, key, exec);
        }
    }

    public static void removeFXExec(int entityId, String key) {
        ifxExecutorTable.remove(entityId, key);
    }

    /** Call when an entity unloads/dies to avoid leaking rows. */
    public static void clearForEntity(int entityId) {
        fxRuntimeTable.row(entityId).clear();
        ifxExecutorTable.row(entityId).clear();
    }
}
