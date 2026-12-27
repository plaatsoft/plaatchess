package nl.plaatsoft.chess.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChessServiceTest {
    private final ChessService chessService = new ChessService();

    @Test
    void startsWithAStandardBoardAndTwentyLegalMoves() {
        ChessService.GameState game = chessService.newGame();

        assertEquals(64, game.board().size());
        assertEquals(20, game.legalMoves().size());
        assertEquals(4000, game.whiteMaterial());
        assertEquals(4000, game.blackMaterial());
        assertEquals("white", game.turn());
        assertTrue(game.moves().isEmpty());
        assertFalse(game.gameOver());
    }

    @Test
    void acceptsAPlayerMoveAndReturnsAComputerReply() {
        ChessService.GameState game = chessService.playMove(List.of(), "e2e4", 1);

        assertEquals(2, game.moves().size());
        assertEquals("e2e4", game.moves().get(0));
        assertEquals("white", game.turn());
        assertEquals(20, game.legalMoves().size());
    }

    @Test
    void acceptsAPlayerMoveBeforeTheComputerReply() {
        ChessService.GameState playerMove = chessService.playHumanMove(List.of(), "e2e4");

        assertEquals(1, playerMove.moves().size());
        assertEquals("black", playerMove.turn());
        assertFalse(playerMove.gameOver());

        ChessService.GameState computerReply = chessService.playComputerMove(playerMove.moves(), 1);

        assertEquals(2, computerReply.moves().size());
        assertEquals("white", computerReply.turn());
    }

    @Test
    void supportsChoosingBlackAndUndoingACompleteTurn() {
        assertEquals("Computer's turn", chessService.newGame("black").status());

        ChessService.GameState opening = chessService.playComputerMove(List.of(), 1, "black");
        assertEquals(1, opening.moves().size());
        assertEquals("black", opening.turn());
        assertEquals("Your turn", opening.status());

        ChessService.GameState humanMove = chessService.playHumanMove(opening.moves(), "e7e5", "black");
        ChessService.GameState computerReply = chessService.playComputerMove(humanMove.moves(), 1, "black");
        assertEquals(3, computerReply.moves().size());
        assertEquals("black", computerReply.turn());

        ChessService.GameState restored = chessService.undoTurn(computerReply.moves(), "black");
        assertEquals(opening.moves(), restored.moves());
        assertEquals("black", restored.turn());
    }

    @Test
    void acceptsTheAddedAdvancedComputerLevels() {
        for (int difficulty : List.of(4, 5)) {
            ChessService.GameState game = chessService.playMove(List.of(), "e2e4", difficulty);

            assertEquals(2, game.moves().size());
            assertEquals("white", game.turn());
        }
    }

    @Test
    void undoTurnRestoresThePositionBeforeThePlayerAndComputerMoves() {
        ChessService.GameState initial = chessService.newGame();
        ChessService.GameState afterTurn = chessService.playMove(List.of(), "e2e4", 1);

        ChessService.GameState restored = chessService.undoTurn(afterTurn.moves());

        assertEquals(initial.board(), restored.board());
        assertEquals(initial.legalMoves(), restored.legalMoves());
        assertTrue(restored.moves().isEmpty());
        assertEquals("white", restored.turn());
        assertFalse(restored.gameOver());
    }

    @Test
    void rejectsUndoWhenThereIsNoTurnToUndo() {
        assertThrows(IllegalArgumentException.class, () -> chessService.undoTurn(List.of()));
    }

    @Test
    void rejectsAnIllegalMoveWithoutChangingTheGame() {
        assertThrows(IllegalArgumentException.class, () -> chessService.playMove(List.of(), "e2e5", 1));
        assertEquals(20, chessService.newGame().legalMoves().size());
    }

    @Test
    void rejectsMovesFromTheWrongSideAndUnknownDifficulty() {
        assertThrows(IllegalArgumentException.class, () -> chessService.playMove(List.of("e2e4"), "d7d5", 1));
        assertThrows(IllegalArgumentException.class, () -> chessService.playMove(List.of(), "e2e4", 6));
    }
}