package com.mtm2.jpodman;

import java.nio.file.Path;
import java.util.Optional;

/** Current game folder and optional executable information. */
public record GameInstall(
        Path rootFolder,
        Optional<Path> executable,
        String versionLabel,
        String gameName,
        GameKind game,
        Optional<Integer> executablePodLimit,
        boolean mtmExecutable,
        Optional<MonsterVersionInfo> versionInfo,
        Optional<Integer> monsterIniPodLimit) {
    public Path podIniPath() {
        return rootFolder.resolve("pod.ini");
    }

    public Path monsterIniPath() {
        return rootFolder.resolve("system").resolve("monster.ini");
    }

    public boolean canLaunch() {
        return executable.isPresent();
    }

    public Optional<Integer> warningPodLimit() {
        return monsterIniPodLimit
                .or(() -> executablePodLimit)
                .or(() -> versionInfo.map(MonsterVersionInfo::suggestedPodLimit));
    }

    /**
     * The track list rules of the detected engine. A build read from its version resource
     * gives its own; when no version is known the newest engine's rules apply
     * ({@link TrackRules#CP4}: every situation file is its own track).
     */
    public TrackRules trackRules() {
        return versionInfo.map(MonsterVersionInfo::trackRules).orElse(TrackRules.CP4);
    }

    public boolean hasMtmExecutable() {
        return mtmExecutable;
    }
}
