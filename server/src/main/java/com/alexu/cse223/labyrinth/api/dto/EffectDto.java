package com.alexu.cse223.labyrinth.api.dto;

/**
 * One timed effect on the hero.
 *
 * @param id        effect identifier, e.g. {@code LAMP_GUTTER}
 * @param turnsLeft turns remaining
 */
public record EffectDto(String id, int turnsLeft) {
}
