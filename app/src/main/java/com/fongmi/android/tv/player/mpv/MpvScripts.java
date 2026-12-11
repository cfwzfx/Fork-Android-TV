package com.fongmi.android.tv.player.mpv;

import com.github.catvod.utils.Path;
import com.github.catvod.utils.Prefers;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

public final class MpvScripts {

    public static final String PREFERENCE_KEY = "mpv_scripts";
    public static final int MAX_TITLE_LENGTH = 64;
    public static final int MAX_COMMAND_LENGTH = 1024;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    private MpvScripts() {
    }

    public static List<Item> read() throws JSONException {
        JSONArray array = new JSONArray(Prefers.getString(PREFERENCE_KEY, "[]"));
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) items.add(readItem(array.getJSONObject(i)));
        return items;
    }

    private static Item readItem(JSONObject object) throws JSONException {
        String id = object.getString("id");
        if (!id.matches("[a-f0-9]{32}")) throw new JSONException("Invalid script ID");
        String name = object.getString("fileName");
        String command = object.optString("command", "");
        String legacyBinding = object.optString("binding", "");
        boolean automatic = object.getBoolean("automatic");
        if (!legacyBinding.isEmpty()) {
            if (!command.isEmpty()) throw new JSONException("Invalid command button");
            command = "script-binding " + validateBinding(legacyBinding);
        }
        if (!command.isEmpty()) {
            command = validateCommand(command);
            if (automatic || !name.isEmpty()) throw new JSONException("Invalid command button");
        } else if (!name.equals(new File(name).getName()) || name.contains("\\") || !name.endsWith(".lua")) {
            throw new JSONException("Invalid script filename");
        }
        return new Item(id, validateTitle(object.getString("title")), name, automatic, object.getBoolean("enabled"), command, object.optBoolean("hidden", false));
    }

    private static void write(List<Item> items) throws JSONException {
        JSONArray array = new JSONArray();
        for (Item item : items) array.put(writeItem(item));
        Prefers.put(PREFERENCE_KEY, array.toString());
    }

    private static JSONObject writeItem(Item item) throws JSONException {
        return new JSONObject().put("id", item.id).put("title", item.title).put("fileName", item.fileName).put("automatic", item.automatic).put("enabled", item.enabled).put("command", item.command).put("hidden", item.hidden);
    }

    private static String validateTitle(String title) throws JSONException {
        title = title.strip();
        if (title.isEmpty() || title.length() > MAX_TITLE_LENGTH || title.indexOf('\0') >= 0) throw new JSONException("Invalid title");
        return title;
    }

    private static String validateBinding(String binding) throws JSONException {
        binding = binding.strip();
        int slash = binding.indexOf('/');
        if (slash <= 0 || slash == binding.length() - 1 || binding.length() > 256 || binding.chars().anyMatch(Character::isISOControl)) throw new JSONException("Use script-name/action-name");
        return binding;
    }

    private static String validateCommand(String command) throws JSONException {
        command = command.strip();
        if (command.isEmpty() || command.length() > MAX_COMMAND_LENGTH || command.chars().anyMatch(Character::isISOControl)) throw new JSONException("Invalid command");
        return command;
    }

    public static synchronized Item addCommand(String title, String command) throws JSONException {
        List<Item> items = read();
        Item item = new Item(UUID.randomUUID().toString().replace("-", ""), validateTitle(title), "", false, true, validateCommand(command), false);
        items.add(item);
        write(items);
        return item;
    }

    public static synchronized void updateCommand(String id, String title, String command) throws JSONException {
        String validatedTitle = validateTitle(title);
        String validatedCommand = validateCommand(command);
        List<Item> items = read();
        int index = requireIndex(items, id);
        Item item = items.get(index);
        if (!item.isCommand()) throw new JSONException("Item is not a command button");
        items.set(index, new Item(item.id, validatedTitle, "", false, item.enabled, validatedCommand, item.hidden));
        write(items);
    }

    private static int requireIndex(List<Item> items, String id) throws JSONException {
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(id)) return i;
        throw new JSONException("Script was deleted");
    }

    public static void setEnabled(String id, boolean enabled) throws JSONException {
        update(id, item -> new Item(item.id, item.title, item.fileName, item.automatic, enabled, item.command, item.hidden));
    }

    public static void setHidden(String id, boolean hidden) throws JSONException {
        update(id, item -> new Item(item.id, item.title, item.fileName, item.automatic, item.enabled, item.command, hidden));
    }

    public static synchronized void move(String buttonId, String neighborButtonId) throws JSONException {
        List<Item> items = read();
        int index = requireIndex(items, buttonId);
        int neighborIndex = requireIndex(items, neighborButtonId);
        if (items.get(index).automatic || items.get(neighborIndex).automatic) throw new JSONException("Only action buttons can be moved");
        if (index == neighborIndex) return;
        Collections.swap(items, index, neighborIndex);
        write(items);
    }

    private static synchronized void update(String id, UnaryOperator<Item> operation) throws JSONException {
        List<Item> items = read();
        int index = requireIndex(items, id);
        items.set(index, operation.apply(items.get(index)));
        write(items);
    }

    public static synchronized void delete(String id) throws IOException, JSONException {
        List<Item> items = read();
        int index = requireIndex(items, id);
        deleteFiles(items.get(index));
        items.remove(index);
        write(items);
    }

    private static void deleteFiles(Item item) throws IOException {
        if (item.isCommand()) {
            deleteFile(item.runner());
            deleteEmptyDirectory(item.runner().getParentFile());
            return;
        }
        deleteLuaFiles(item);
        deleteLegacyFiles(item);
    }

    private static void deleteLuaFiles(Item item) throws IOException {
        deleteFile(item.source());
        if (!item.automatic) {
            deleteFile(item.runner());
        } else {
            File startup = item.startup();
            deleteFile(startup);
            deleteEmptyDirectory(startup.getParentFile());
        }
        deleteEmptyDirectory(item.source().getParentFile());
    }

    private static void deleteLegacyFiles(Item item) throws IOException {
        File legacy = Path.files("mpv-scripts/" + item.id);
        deleteFile(new File(legacy, item.fileName));
        if (!item.automatic) {
            deleteFile(new File(legacy, "tv_" + item.id + ".lua"));
        } else {
            File startup = new File(Path.cache("mpv-scripts/" + item.id), item.fileName);
            deleteFile(startup);
            deleteEmptyDirectory(startup.getParentFile());
        }
        deleteEmptyDirectory(legacy);
    }

    private static void deleteEmptyDirectory(File directory) throws IOException {
        String[] remaining = directory.list();
        if (remaining != null && remaining.length == 0 && !directory.delete()) throw new IOException("Unable to delete script directory");
    }

    private static void deleteFile(File file) throws IOException {
        if (file.exists() && !file.delete()) throw new IOException("Unable to delete " + file.getName());
    }

    public static final class Item {

        public final String id;
        public final String title;
        public final String fileName;
        public final boolean automatic;
        public final boolean enabled;
        public final String command;
        public final boolean hidden;

        private Item(String id, String title, String fileName, boolean automatic, boolean enabled, String command, boolean hidden) {
            this.id = id;
            this.title = title;
            this.fileName = fileName;
            this.automatic = automatic;
            this.enabled = enabled;
            this.command = command;
            this.hidden = hidden;
        }

        public boolean isCommand() {
            return !command.isEmpty();
        }

        File source() {
            return new File(Path.mpv("lua/" + id), fileName);
        }

        File runner() {
            return isCommand() ? new File(Path.cache("mpv-command-buttons"), "tv_" + id + ".lua") : new File(source().getParentFile(), "tv_" + id + ".lua");
        }

        File startup() {
            return new File(Path.mpv("lua/.startup/" + id), fileName);
        }
    }
}
