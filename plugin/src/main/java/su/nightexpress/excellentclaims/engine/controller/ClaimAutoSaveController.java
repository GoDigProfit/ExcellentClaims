package su.nightexpress.excellentclaims.engine.controller;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.excellentclaims.api.ClaimPlugin;
import su.nightexpress.excellentclaims.api.core.AbstractController;
import su.nightexpress.excellentclaims.engine.ModuleRegistry;
import su.nightexpress.excellentclaims.engine.settings.EngineSettings;

@NullMarked
public class ClaimAutoSaveController extends AbstractController {

    /** Other programs, such as the web game, read the claims from the database. */
    private static final int DATABASE_INTERVAL = 1;

    private final ModuleRegistry modules;
    private final EngineSettings settings;
    private final boolean        database;

    public ClaimAutoSaveController(ClaimPlugin plugin, ModuleRegistry modules, EngineSettings settings,
                                   boolean database) {
        super(plugin);
        this.modules = modules;
        this.settings = settings;
        this.database = database;
    }

    @Override
    public void onStart() {
        this.runSaveTask();
    }

    @Override
    protected void onReload() {
        this.stopTasks();
        this.runSaveTask();
    }

    @Override
    protected void onShutdown() {
        this.saveClaims();
    }

    private void runSaveTask() {
        if (this.database) {
            // On the main thread, which changes the claims, so that no change is saved half done.
            // It only copies them: the storage has its own thread for the database.
            this.addSecondsTask(this::saveClaims, DATABASE_INTERVAL);
            return;
        }
        this.addAsyncSecondsTask(this::saveClaims, this.settings.getAutoSaveInterval());
    }

    public void saveClaims() {
        this.modules.values().forEach(module -> {
            module.getDataService().saveDirty();
        });
    }
}
