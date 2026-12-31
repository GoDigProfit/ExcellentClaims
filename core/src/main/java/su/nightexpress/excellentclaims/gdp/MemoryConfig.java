package su.nightexpress.excellentclaims.gdp;

import java.io.File;

import org.jspecify.annotations.NullMarked;

import su.nightexpress.nightcore.config.FileConfig;

/**
 * A config without a file. The codecs of the plugin only work with a {@link FileConfig}, which always reads and creates
 * its file.
 */
@NullMarked
public final class MemoryConfig extends FileConfig {

    // A path that always exists, so that nightcore does not create it.
    private static final File NO_FILE = new File(".");

    @SuppressWarnings("deprecation") // The only constructor that a subclass can use.
    public MemoryConfig() {
        super(NO_FILE);
    }

    @Override
    public void load() {
        // Nothing to read: it starts empty.
    }

    @Override
    public void save() {
        // Nothing to write.
    }
}
