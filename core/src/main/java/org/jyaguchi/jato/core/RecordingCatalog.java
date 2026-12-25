package org.jyaguchi.jato.core;

import java.nio.file.*;
import java.util.*;

/** In-memory per-device references to user-selected local recordings.
 * Does not upload, copy, execute, decode, synchronize or validate device provenance. */
public final class RecordingCatalog {
    private final Set<UUID> devices;
    private final Map<UUID,Path> recordings=new HashMap<>();
    private static final Set<String> EXTENSIONS=Set.of(".mp4",".mov",".avi",".mkv",".webm",".m4v");
    public RecordingCatalog(Collection<UUID> devices){this.devices=new HashSet<>(devices);}
    public void addDevice(UUID device){devices.add(Objects.requireNonNull(device));}
    public void attach(UUID device,Path file){
        requireDevice(device);
        Path p=Objects.requireNonNull(file).toAbsolutePath().normalize();
        String name=p.getFileName().toString().toLowerCase(Locale.ROOT);
        if(!Files.isRegularFile(p)||!Files.isReadable(p)||EXTENSIONS.stream().noneMatch(name::endsWith))
            throw new IllegalArgumentException("Choose a readable local video file (MP4, MOV, AVI, MKV, WebM, M4V).");
        recordings.put(device,p);
    }
    public Optional<Path> recording(UUID device){requireDevice(device);return Optional.ofNullable(recordings.get(device));}
    public void remove(UUID device){requireDevice(device);recordings.remove(device);}
    private void requireDevice(UUID device){if(!devices.contains(device))throw new IllegalArgumentException("Unknown recording target");}
}
