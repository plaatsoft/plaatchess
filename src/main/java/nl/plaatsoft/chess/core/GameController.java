package nl.plaatsoft.chess.core;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;

@Controller
class PageController {
    @GetMapping("/")
    String home() {
        return "index";
    }
}

@RestController
@RequestMapping("/api/game")
class GameController {
    private final ChessService chessService;

    GameController(ChessService chessService) {
        this.chessService = chessService;
    }

    @GetMapping
    ChessService.GameState newGame(@RequestParam(defaultValue = "white") String humanColor) {
        return chessService.newGame(humanColor);
    }

    @PostMapping("/move")
    ChessService.GameState playHumanMove(@RequestBody HumanMoveRequest request) {
        return chessService.playHumanMove(request.moves(), request.move(), request.humanColor());
    }

    @PostMapping("/computer-move")
    ChessService.GameState playComputerMove(@RequestBody ComputerMoveRequest request) {
        return chessService.playComputerMove(request.moves(), request.difficulty(), request.humanColor());
    }

    @PostMapping("/undo")
    ChessService.GameState undoTurn(@RequestBody UndoRequest request) {
        return chessService.undoTurn(request.moves(), request.humanColor());
    }

    record HumanMoveRequest(List<String> moves, String move, String humanColor) {
    }

    record ComputerMoveRequest(List<String> moves, int difficulty, String humanColor) {
    }

    record UndoRequest(List<String> moves, String humanColor) {
    }
}

@RestControllerAdvice
class GameErrorHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> handleInvalidMove(IllegalArgumentException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", exception.getMessage()));
    }
}