package com.alexu.cse223.labyrinth.api;

import com.alexu.cse223.labyrinth.api.dto.ActionRequest;
import com.alexu.cse223.labyrinth.api.dto.CreateGameRequest;
import com.alexu.cse223.labyrinth.api.dto.DtoMapper;
import com.alexu.cse223.labyrinth.api.dto.GameStateDto;
import com.alexu.cse223.labyrinth.api.dto.HudDto;
import com.alexu.cse223.labyrinth.api.dto.MoveRequest;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.facade.GameFacade;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Thin REST controller for the game session lifecycle and turns. */
@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameFacade facade;
    private final DtoMapper mapper;

    /**
     * Creates the controller.
     *
     * @param facade single domain entry point
     * @param mapper DTO mapper
     */
    public GameController(GameFacade facade, DtoMapper mapper) {
        this.facade = facade;
        this.mapper = mapper;
    }

    /**
     * Starts a session.
     *
     * @param request player name, maze, level, optional seed and rule set
     * @return 201 with the initial state
     * @throws IllegalArgumentException if the maze ID or level is missing or invalid
     */
    @PostMapping
    public ResponseEntity<GameStateDto> createGame(@RequestBody CreateGameRequest request) {
        if (request == null || request.getMazeId() == null || request.getLevel() == null) {
            throw new IllegalArgumentException("mazeId and level are required");
        }
        GameState state = facade.startGame(request.getPlayerName(), request.getMazeId(),
            request.getLevel(), request.getSeed(), request.getRuleSet(), request.getCharacterId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(state));
    }

    /**
     * Returns a session.
     *
     * @param id session ID
     * @return 200 with the state
     */
    @GetMapping("/{id}")
    public ResponseEntity<GameStateDto> getGame(@PathVariable String id) {
        return ResponseEntity.ok(toDto(facade.getGameState(id)));
    }

    /**
     * Plays one MOVE turn.
     *
     * @param id      session ID
     * @param request direction payload
     * @return 200 with the updated state
     * @throws IllegalArgumentException if the direction is missing or invalid
     */
    @PostMapping("/{id}/moves")
    public ResponseEntity<GameStateDto> makeMove(@PathVariable String id,
                                                 @RequestBody MoveRequest request) {
        if (request == null || request.getDirection() == null || request.getDirection().isBlank()) {
            throw new IllegalArgumentException("Movement direction is required");
        }
        return ResponseEntity.ok(toDto(facade.move(id, parseDirection(request.getDirection()))));
    }

    /**
     * Plays one turn with any action of the session's rule set.
     *
     * @param id      session ID
     * @param request action type and optional direction
     * @return 200 with the updated state
     * @throws IllegalArgumentException if the type is missing or the direction is invalid
     */
    @PostMapping("/{id}/actions")
    public ResponseEntity<GameStateDto> act(@PathVariable String id,
                                            @RequestBody ActionRequest request) {
        if (request == null || request.getType() == null || request.getType().isBlank()) {
            throw new IllegalArgumentException("Action type is required");
        }
        Direction direction = request.getDirection() == null || request.getDirection().isBlank()
            ? null
            : parseDirection(request.getDirection());
        return ResponseEntity.ok(toDto(facade.act(id, request.getType(), direction)));
    }

    /**
     * Returns the event-projected HUD.
     *
     * @param id session ID
     * @return 200 with the HUD
     */
    @GetMapping("/{id}/hud")
    public ResponseEntity<HudDto> getHud(@PathVariable String id) {
        return ResponseEntity.ok(facade.getHud(id));
    }

    /**
     * Restarts a session with the same maze, level, seed and rule set.
     *
     * @param id session ID
     * @return 200 with the new session's state
     */
    @PostMapping("/{id}/restart")
    public ResponseEntity<GameStateDto> restartGame(@PathVariable String id) {
        return ResponseEntity.ok(toDto(facade.restart(id)));
    }

    /**
     * Deletes a session.
     *
     * @param id session ID
     * @return 204 with no body
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteGame(@PathVariable String id) {
        facade.deleteGame(id);
        return ResponseEntity.noContent().build();
    }

    private GameStateDto toDto(GameState state) {
        return mapper.toGameState(state, facade.getHud(state.getGameId()));
    }

    private static Direction parseDirection(String value) {
        try {
            return Direction.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid direction: " + value);
        }
    }
}
