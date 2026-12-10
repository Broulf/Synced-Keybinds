package org.broulf.syncedkeybinds;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.KnownFolders;
import com.sun.jna.platform.win32.Shell32Util;

import java.io.IOException;
import java.io.Reader;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

final class ProfileStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path directory;
    private final Path profile;
    private final Path lockFile;

    ProfileStore(Path directory, UUID playerId) {
        this.directory = directory;
        profile = directory.resolve(playerId + ".json");
        lockFile = directory.resolve(playerId + ".lock");
    }

    static Path documents() {
        if (Platform.isWindows()) {
            try {
                return Path.of(Shell32Util.getKnownFolderPath(KnownFolders.FOLDERID_Documents));
            } catch (RuntimeException | LinkageError exception) {
                SyncedKeybinds.LOGGER.warn("Could not locate the Windows Documents folder", exception);
            }
        }
        return Path.of(System.getProperty("user.home"), "Documents");
    }

    KeybindProfile.Update sync(Map<String, KeybindProfile.Current> current,
                              Map<String, KeybindProfile.Assignment> previous,
                              double currentSensitivity, Double previousSensitivity,
                              Map<String, JsonElement> currentVideo,
                              Map<String, JsonElement> previousVideo) throws IOException {
        Files.createDirectories(directory);
        try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock lock = channel.tryLock()) {
            if (lock == null) {
                return null;
            }
            KeybindProfile saved = read(profile, KeybindProfile.class, KeybindProfile.EMPTY);
            List<List<String>> aliases = readAliases();
            KeybindProfile.Update update = saved.reconcile(current, previous, currentSensitivity,
                    previousSensitivity, currentVideo, previousVideo, aliases);
            if (!saved.equals(update.profile())) {
                write(update.profile());
            }
            return update;
        } catch (OverlappingFileLockException exception) {
            return null;
        }
    }

    private List<List<String>> readAliases() throws IOException {
        Path file = directory.resolve("aliases.json");
        String[][] groups = read(file, String[][].class, new String[0][]);
        Set<String> seen = new HashSet<>();
        for (String[] group : groups) {
            if (group == null || group.length < 2) {
                throw new IOException(file + " must contain groups of two or more key mapping IDs");
            }
            for (String id : group) {
                if (id == null || id.isBlank() || !seen.add(id)) {
                    throw new IOException(file + " contains an empty or repeated key mapping ID");
                }
            }
        }
        return Arrays.stream(groups).map(List::of).toList();
    }

    private static <T> T read(Path file, Class<T> type, T missing) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            return Objects.requireNonNull(GSON.fromJson(reader, type));
        } catch (NoSuchFileException exception) {
            return missing;
        } catch (RuntimeException exception) {
            throw new IOException("Invalid keybind data in " + file, exception);
        }
    }

    private void write(KeybindProfile updated) throws IOException {
        Path temporary = Files.createTempFile(directory, "keybinds-", ".tmp");
        try {
            Files.writeString(temporary, GSON.toJson(updated) + System.lineSeparator());
            try {
                Files.move(temporary, profile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, profile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
