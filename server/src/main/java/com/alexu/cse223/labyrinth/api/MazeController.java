package com.alexu.cse223.labyrinth.api;

import com.alexu.cse223.labyrinth.api.dto.DtoMapper;
import com.alexu.cse223.labyrinth.api.dto.MazeSummaryDto;
import com.alexu.cse223.labyrinth.facade.GameFacade;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller listing the available mazes. */
@RestController
@RequestMapping("/api/mazes")
public class MazeController {

    private final GameFacade facade;
    private final DtoMapper mapper;

    /**
     * Creates the controller.
     *
     * @param facade single domain entry point
     * @param mapper DTO mapper
     */
    public MazeController(GameFacade facade, DtoMapper mapper) {
        this.facade = facade;
        this.mapper = mapper;
    }

    /**
     * Lists every loaded maze with its theme.
     *
     * @return 200 with maze summaries
     */
    @GetMapping
    public ResponseEntity<List<MazeSummaryDto>> listMazes() {
        return ResponseEntity.ok(
            facade.listMazes().stream().map(mapper::toMazeSummary).toList());
    }
}
