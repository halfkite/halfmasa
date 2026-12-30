package io.github.halfmasa.xaerobinding.binding;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Function;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;
import fi.dy.masa.malilib.interfaces.IClientTickHandler;

import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;

public final class WorldBindingStore implements IClientTickHandler
{
    public static final String FILE_NAME = "xaero-world-binding.json";
    private static final String LEGACY_FILE_NAME = ".halfmasa-xaero-binding.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final WorldBindingStore INSTANCE = new WorldBindingStore();
    private static WorldSession session;

    private WorldBindingStore()
    {
    }

    public static WorldBindingStore getInstance()
    {
        return INSTANCE;
    }

    public static String resolveMinimapRoot(String original)
    {
        return resolve(original, file -> firstNonBlank(file.minimapRootId, file.worldMapRootId),
                (file, value) -> file.minimapRootId = value);
    }

    public static String resolveWorldMapRoot(String original)
    {
        return resolve(original, file -> firstNonBlank(file.worldMapRootId, file.minimapRootId),
                (file, value) -> file.worldMapRootId = value);
    }

    @Override
    public void onClientTick(Minecraft client)
    {
        ensureCurrentWorldBinding();
    }

    public static synchronized void ensureCurrentWorldBinding()
    {
        WorldSession current = currentSession();
        if (current == null || !Configs.ENABLE_WORLD_BINDING.getBooleanValue())
        {
            return;
        }

        Path worldRoot = current.root;
        try
        {
            BindingFile binding = current.binding();
            boolean changed = false;
            if (binding.minimapRootId == null || binding.minimapRootId.isBlank())
            {
                String minimapId = firstNonBlank(binding.worldMapRootId, current.pending.minimapRootId);
                if (minimapId != null)
                {
                    binding.minimapRootId = minimapId;
                    changed = true;
                }
            }
            if (binding.worldMapRootId == null || binding.worldMapRootId.isBlank())
            {
                String worldMapId = firstNonBlank(binding.minimapRootId, current.pending.worldMapRootId);
                if (worldMapId != null)
                {
                    binding.worldMapRootId = worldMapId;
                    changed = true;
                }
            }
            if (changed)
            {
                save(worldRoot, binding);
            }
            Path file = bindingFile(worldRoot);
            if (!current.logged && Files.exists(file))
            {
                current.logged = true;
                XaeroWorldBinding.LOGGER.info("Singleplayer Xaero binding file: {}", file);
            }
        }
        catch (RuntimeException | IOException exception)
        {
            current.binding = null;
            XaeroWorldBinding.LOGGER.error("Failed to initialize {} in {}", FILE_NAME, worldRoot, exception);
        }
    }

    private static synchronized String resolve(
            String original,
            Function<BindingFile, String> getter,
            BindingSetter setter)
    {
        WorldSession current = currentSession();
        if (current == null || original == null || original.isBlank())
        {
            return original;
        }

        // Allow enabling binding mid-session without reusing callbacks from another save.
        setter.set(current.pending, original);
        if (!Configs.ENABLE_WORLD_BINDING.getBooleanValue())
        {
            return original;
        }

        Path worldRoot = current.root;
        try
        {
            BindingFile binding = current.binding();
            String stored = getter.apply(binding);
            if (stored != null && !stored.isBlank())
            {
                return stored;
            }

            setter.set(binding, original);
            save(worldRoot, binding);
            return original;
        }
        catch (RuntimeException | IOException exception)
        {
            current.binding = null;
            XaeroWorldBinding.LOGGER.error("Failed to read or write {} in {}", FILE_NAME, worldRoot, exception);
            return original;
        }
    }

    private static WorldSession currentSession()
    {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        Path root = getSingleplayerWorldRoot();
        if (server == null || root == null)
        {
            session = null;
        }
        else if (session == null || session.server != server || !session.root.equals(root))
        {
            session = new WorldSession(server, root);
        }
        return session;
    }

    private static final class WorldSession
    {
        final IntegratedServer server;
        final Path root;
        final BindingFile pending = new BindingFile();
        BindingFile binding;
        boolean logged;

        WorldSession(IntegratedServer server, Path root)
        {
            this.server = server;
            this.root = root;
        }

        BindingFile binding()
        {
            if (binding == null)
            {
                binding = readUnchecked(root);
            }
            return binding;
        }
    }

    private static String firstNonBlank(String preferred, String fallback)
    {
        if (preferred != null && !preferred.isBlank())
        {
            return preferred;
        }
        return fallback != null && !fallback.isBlank() ? fallback : null;
    }

    public static Path getSingleplayerWorldRoot()
    {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? null : server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
    }

    private static BindingFile readUnchecked(Path worldRoot)
    {
        try
        {
            Path file = bindingFile(worldRoot);
            Path legacyFile = worldRoot.resolve(LEGACY_FILE_NAME);
            boolean migrateLegacyFile = !Files.exists(file) && Files.exists(legacyFile);
            Path source = migrateLegacyFile ? legacyFile : file;
            if (!Files.exists(source))
            {
                return new BindingFile();
            }

            BindingFile binding;
            try (Reader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8))
            {
                binding = GSON.fromJson(reader, BindingFile.class);
                if (binding == null || binding.schema != 1)
                {
                    throw new IOException("Unsupported or empty binding file");
                }
            }

            if (migrateLegacyFile)
            {
                migrateLegacyFile(worldRoot, legacyFile, binding);
            }
            return binding;
        }
        catch (IOException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    private static void save(Path worldRoot, BindingFile binding) throws IOException
    {
        Path file = bindingFile(worldRoot);
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(FILE_NAME + ".tmp");

        try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8))
        {
            GSON.toJson(binding, writer);
        }

        try
        {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (AtomicMoveNotSupportedException ignored)
        {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Path bindingFile(Path worldRoot)
    {
        return worldRoot.resolve("config").resolve("halfmasa").resolve(FILE_NAME);
    }

    private static void migrateLegacyFile(Path worldRoot, Path legacyFile, BindingFile binding)
    {
        try
        {
            save(worldRoot, binding);
            Files.deleteIfExists(legacyFile);
            XaeroWorldBinding.LOGGER.info("Migrated {} to {}", legacyFile, bindingFile(worldRoot));
        }
        catch (IOException exception)
        {
            XaeroWorldBinding.LOGGER.warn("Failed to migrate legacy world binding file {}", legacyFile, exception);
        }
    }

    private interface BindingSetter
    {
        void set(BindingFile file, String value);
    }

    private static final class BindingFile
    {
        int schema = 1;
        String minimapRootId;
        String worldMapRootId;
    }
}
