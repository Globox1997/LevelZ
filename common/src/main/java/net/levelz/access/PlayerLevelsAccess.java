package net.levelz.access;

import java.util.Map;
import java.util.UUID;

public interface PlayerLevelsAccess {

    Map<UUID, Integer> getPlayerLevels();

}
