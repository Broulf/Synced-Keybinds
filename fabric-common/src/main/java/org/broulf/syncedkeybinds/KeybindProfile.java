package org.broulf.syncedkeybinds;

import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

record KeybindProfile(int version, List<Binding> bindings, Double mouseSensitivity,
                      Map<String, JsonElement> videoSettings) {
    static final KeybindProfile EMPTY = new KeybindProfile(1, List.of(), null, Map.of());

    KeybindProfile {
        if (version != 1) {
            throw new IllegalArgumentException("Unsupported keybind profile version " + version);
        }
        if (mouseSensitivity != null && !(mouseSensitivity >= 0.0 && mouseSensitivity <= 1.0)) {
            throw new IllegalArgumentException("Mouse sensitivity must be between 0 and 1");
        }
        videoSettings = videoSettings == null ? Map.of() : Map.copyOf(videoSettings);
        bindings = bindings.stream().sorted(Comparator.comparing(binding -> binding.ids().getFirst())).toList();
        Set<String> ids = new HashSet<>();
        for (Binding binding : bindings) {
            for (String id : binding.ids()) {
                if (!ids.add(id)) {
                    throw new IllegalArgumentException("Duplicate key mapping ID " + id);
                }
            }
        }
    }

    Update reconcile(Map<String, Current> current, Map<String, Assignment> previous,
                     double currentSensitivity, Double previousSensitivity,
                     Map<String, JsonElement> currentVideo, Map<String, JsonElement> previousVideo,
                     List<List<String>> aliases) {
        Set<Binding> saved = new LinkedHashSet<>(bindings);
        Map<String, Binding> byId = new HashMap<>();
        saved.forEach(binding -> index(byId, binding));
        mergeConfiguredAliases(current.keySet(), aliases, saved, byId);
        splitCoexistingIds(current.keySet(), saved, byId);

        Map<Label, Binding> savedLabels = uniqueByLabel(saved, Binding::label);
        Map<Label, String> currentLabels = uniqueByLabel(current.keySet(), id -> current.get(id).label());
        Map<String, Assignment> selected = new LinkedHashMap<>();
        Set<Binding> updated = new LinkedHashSet<>();
        Set<Binding> matched = new HashSet<>();

        current.forEach((id, local) -> {
            Binding match = byId.get(id);
            if (match == null && id.equals(currentLabels.get(local.label()))) {
                Binding candidate = savedLabels.get(local.label());
                if (candidate != null && candidate.ids().stream().noneMatch(current::containsKey)) {
                    match = candidate;
                }
            }

            Assignment assignment = local.assignment();
            if (match == null) {
                updated.add(new Binding(List.of(id), local.label(), assignment));
            } else {
                matched.add(match);
                Assignment lastSeen = previous.get(id);
                if (lastSeen == null || lastSeen.equals(assignment)) {
                    assignment = match.assignment();
                }
                List<String> ids = new ArrayList<>(match.ids());
                if (!ids.contains(id)) {
                    ids.add(id);
                }
                Label label = match.label() == null ? local.label() : match.label();
                updated.add(new Binding(ids, label, assignment));
            }
            selected.put(id, assignment);
        });

        saved.removeAll(matched);
        saved.addAll(updated);
        boolean sensitivityEdited = previousSensitivity != null
                && Double.compare(currentSensitivity, previousSensitivity) != 0;
        double selectedSensitivity = mouseSensitivity == null || sensitivityEdited
                ? currentSensitivity : mouseSensitivity;

        Map<String, JsonElement> selectedVideo = new LinkedHashMap<>(videoSettings);
        currentVideo.forEach((id, value) -> {
            JsonElement lastSeen = previousVideo.get(id);
            if (lastSeen != null && !lastSeen.equals(value)) {
                selectedVideo.put(id, value);
            } else {
                selectedVideo.putIfAbsent(id, value);
            }
        });
        return new Update(new KeybindProfile(version, List.copyOf(saved), selectedSensitivity, selectedVideo),
                selected);
    }

    private static void mergeConfiguredAliases(Set<String> current, List<List<String>> aliases,
                                               Set<Binding> saved, Map<String, Binding> byId) {
        for (List<String> group : aliases) {
            List<Binding> sources = group.stream().map(byId::get).filter(Objects::nonNull).distinct().toList();
            Set<String> ids = new LinkedHashSet<>(group);
            sources.forEach(binding -> ids.addAll(binding.ids()));
            if (sources.isEmpty() || ids.stream().filter(current::contains).limit(2).count() > 1) {
                continue;
            }
            Binding preferred = sources.getFirst();
            Binding merged = new Binding(List.copyOf(ids), preferred.label(), preferred.assignment());
            saved.removeAll(sources);
            saved.add(merged);
            index(byId, merged);
        }
    }

    private static void splitCoexistingIds(Set<String> current, Set<Binding> saved, Map<String, Binding> byId) {
        for (Binding binding : List.copyOf(saved)) {
            List<String> present = binding.ids().stream().filter(current::contains).toList();
            if (present.size() <= 1) {
                continue;
            }
            // Keep the shared history with the first registered ID in the saved group.
            List<String> separate = present.subList(1, present.size());
            List<String> remaining = binding.ids().stream().filter(id -> !separate.contains(id)).toList();
            saved.remove(binding);
            Binding primary = new Binding(remaining, binding.label(), binding.assignment());
            saved.add(primary);
            index(byId, primary);
            for (String id : separate) {
                Binding distinct = new Binding(List.of(id), binding.label(), binding.assignment());
                saved.add(distinct);
                index(byId, distinct);
            }
        }
    }

    private static void index(Map<String, Binding> byId, Binding binding) {
        binding.ids().forEach(id -> byId.put(id, binding));
    }

    private static <T> Map<Label, T> uniqueByLabel(Iterable<T> values, Function<T, Label> labelOf) {
        Map<Label, T> unique = new HashMap<>();
        Set<Label> repeated = new HashSet<>();
        for (T value : values) {
            Label label = labelOf.apply(value);
            if (label != null && unique.putIfAbsent(label, value) != null) {
                repeated.add(label);
            }
        }
        unique.keySet().removeAll(repeated);
        return unique;
    }

    record Binding(List<String> ids, Label label, Assignment assignment) {
        Binding {
            ids = List.copyOf(ids);
            if (ids.isEmpty() || ids.stream().anyMatch(String::isBlank)) {
                throw new IllegalArgumentException("Key mapping IDs must be non-empty");
            }
            Objects.requireNonNull(assignment);
        }
    }

    record Label(String language, String category, String action) {}

    enum KeyType { KEYSYM, SCANCODE, MOUSE }

    // sdlCode is used only for physical keys that have no GLFW equivalent.
    record Assignment(KeyType type, int code, KeyModifier modifier, Integer sdlCode) {
        Assignment(KeyType type, int code, KeyModifier modifier) {
            this(type, code, modifier, null);
        }

        Assignment {
            Objects.requireNonNull(type);
            Objects.requireNonNull(modifier);
        }
    }

    record Current(Label label, Assignment assignment) {}

    record Update(KeybindProfile profile, Map<String, Assignment> selected) {}
}
