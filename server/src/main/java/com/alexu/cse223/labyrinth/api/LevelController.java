package com.alexu.cse223.labyrinth.api;

import com.alexu.cse223.labyrinth.api.dto.DtoMapper;
import com.alexu.cse223.labyrinth.api.dto.LevelSummaryDto;
import com.alexu.cse223.labyrinth.facade.GameFacade;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller listing the registered difficulty levels. */
@RestController
@RequestMapping("/api/levels")
public class LevelController {

    private final GameFacade facade;
    private final DtoMapper mapper;

    /**
     * Creates the controller.
     *
     * @param facade single domain entry point
     * @param mapper DTO mapper
     */
    public LevelController(GameFacade facade, DtoMapper mapper) {
        this.facade = facade;
        this.mapper = mapper;
    }

    /**
     * Lists every registered difficulty level.
     *
     * @return 200 with level summaries
     */
    @GetMapping
    public ResponseEntity<List<LevelSummaryDto>> listLevels() {
        return ResponseEntity.ok(
            facade.listLevels().stream().map(mapper::toLevelSummary).toList());
    }
}
