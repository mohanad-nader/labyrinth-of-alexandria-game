package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.model.Direction;

/**
 * What the player asked for.
 *
 * @param type      action type such as MOVE, DASH, STRIKE, PARRY, FOCUS or FIRE
 * @param direction direction for MOVE and DASH; null for actions that use the hero's facing
 */
public record ActionSpec(String type, Direction direction) {}
