package nl.plaatsoft.chess.core;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class ChessService {
    private static final int MATE_SCORE = 100_000;
    private static final int MAX_HISTORY_LENGTH = 300;

    public GameState newGame() {
        return newGame("white");
    }

    public GameState newGame(String humanColor) {
        return createState(new Board(), List.of(), sideFor(humanColor));
    }

    public GameState playMove(List<String> previousMoves, String userMove, int difficulty) {
        validateDifficulty(difficulty);
        GameState playerState = playHumanMove(previousMoves, userMove);
        return playerState.gameOver() ? playerState : playComputerMove(playerState.moves(), difficulty);
    }

    public GameState playHumanMove(List<String> previousMoves, String userMove) {
        return playHumanMove(previousMoves, userMove, "white");
    }

    public GameState playHumanMove(List<String> previousMoves, String userMove, String humanColor) {
        Side humanSide = sideFor(humanColor);
        if (previousMoves == null || previousMoves.size() >= MAX_HISTORY_LENGTH) {
            throw new IllegalArgumentException("This game cannot accept more moves.");
        }

        Board board = new Board();
        List<String> moves = new ArrayList<>(previousMoves);
        for (String move : moves) {
            applyLegalMove(board, move);
        }
        if (board.getSideToMove() != humanSide || isGameOver(board)) {
            throw new IllegalArgumentException("It is not your turn to move.");
        }

        applyLegalMove(board, userMove);
        moves.add(userMove.toLowerCase(Locale.ROOT));
        return createState(board, moves, humanSide);
    }

    public GameState playComputerMove(List<String> previousMoves, int difficulty) {
        return playComputerMove(previousMoves, difficulty, "white");
    }

    public GameState playComputerMove(List<String> previousMoves, int difficulty, String humanColor) {
        Side humanSide = sideFor(humanColor);
        if (previousMoves == null || previousMoves.size() > MAX_HISTORY_LENGTH) {
            throw new IllegalArgumentException("This game cannot accept more moves.");
        }
        validateDifficulty(difficulty);

        Board board = new Board();
        List<String> moves = new ArrayList<>(previousMoves);
        for (String move : moves) {
            applyLegalMove(board, move);
        }
        Side computerSide = humanSide == Side.WHITE ? Side.BLACK : Side.WHITE;
        if (board.getSideToMove() != computerSide || isGameOver(board)) {
            throw new IllegalArgumentException("It is not the computer's turn to move.");
        }

        Move computerMove = chooseComputerMove(board, difficulty);
        if (computerMove != null) {
            board.doMove(computerMove);
            moves.add(computerMove.toString().toLowerCase(Locale.ROOT));
        }
        return createState(board, moves, humanSide);
    }

    private void validateDifficulty(int difficulty) {
        if (difficulty < 1 || difficulty > 5) {
            throw new IllegalArgumentException("Choose a computer level from 1 to 5.");
        }
    }

    public GameState undoTurn(List<String> previousMoves) {
        return undoTurn(previousMoves, "white");
    }

    public GameState undoTurn(List<String> previousMoves, String humanColor) {
        Side humanSide = sideFor(humanColor);
        if (previousMoves == null || previousMoves.isEmpty()) {
            throw new IllegalArgumentException("There is no turn to undo.");
        }
        if (previousMoves.size() <= (humanSide == Side.WHITE ? 0 : 1)) {
            throw new IllegalArgumentException("There is no turn to undo.");
        }
        if (previousMoves.size() > MAX_HISTORY_LENGTH) {
            throw new IllegalArgumentException("This game cannot accept more moves.");
        }

        Board board = new Board();
        for (String move : previousMoves) {
            applyLegalMove(board, move);
        }

        int movesToUndo = humanSide == Side.WHITE
                ? (previousMoves.size() % 2 == 0 ? 2 : 1)
                : (previousMoves.size() % 2 == 0 ? 1 : 2);
        List<String> moves = new ArrayList<>(previousMoves.subList(0, previousMoves.size() - movesToUndo));
        for (int index = 0; index < movesToUndo; index++) {
            board.undoMove();
        }
        return createState(board, moves, humanSide);
    }

    private Side sideFor(String color) {
        if (color == null) {
            throw new IllegalArgumentException("Choose white or black.");
        }
        return switch (color.toLowerCase(Locale.ROOT)) {
            case "white" -> Side.WHITE;
            case "black" -> Side.BLACK;
            default -> throw new IllegalArgumentException("Choose white or black.");
        };
    }

    private void applyLegalMove(Board board, String notation) {
        if (notation == null || !notation.matches("(?i)[a-h][1-8][a-h][1-8][qrbn]?")) {
            throw new IllegalArgumentException("That move is not valid.");
        }
        Move move = board.legalMoves().stream()
                .filter(candidate -> candidate.toString().equalsIgnoreCase(notation))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("That move is not legal in this position."));
        if (!board.doMove(move)) {
            throw new IllegalArgumentException("That move is not legal in this position.");
        }
    }

    private Move chooseComputerMove(Board board, int difficulty) {
        List<Move> legalMoves = board.legalMoves();
        if (legalMoves.isEmpty()) {
            return null;
        }
        if (difficulty == 1) {
            return legalMoves.get(ThreadLocalRandom.current().nextInt(legalMoves.size()));
        }

        int depth = difficulty;
        Move bestMove = null;
        boolean maximizing = board.getSideToMove() == Side.BLACK;
        int bestScore = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int alpha = Integer.MIN_VALUE;
        int beta = Integer.MAX_VALUE;
        for (Move move : orderedMoves(board, legalMoves)) {
            board.doMove(move);
            int score = search(board, depth - 1, alpha, beta, 1);
            board.undoMove();
            if (maximizing ? score > bestScore : score < bestScore) {
                bestScore = score;
                bestMove = move;
            }
            if (maximizing) {
                alpha = Math.max(alpha, bestScore);
            } else {
                beta = Math.min(beta, bestScore);
            }
        }
        return bestMove;
    }

    private int search(Board board, int depth, int alpha, int beta, int ply) {
        if (board.isMated()) {
            return board.getSideToMove() == Side.BLACK ? -MATE_SCORE + ply : MATE_SCORE - ply;
        }
        if (board.isDraw()) {
            return 0;
        }
        if (depth == 0) {
            return evaluate(board);
        }

        boolean maximizing = board.getSideToMove() == Side.BLACK;
        int best = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (Move move : orderedMoves(board, board.legalMoves())) {
            board.doMove(move);
            int score = search(board, depth - 1, alpha, beta, ply + 1);
            board.undoMove();
            if (maximizing) {
                best = Math.max(best, score);
                alpha = Math.max(alpha, best);
            } else {
                best = Math.min(best, score);
                beta = Math.min(beta, best);
            }
            if (beta <= alpha) {
                break;
            }
        }
        return best;
    }

    private List<Move> orderedMoves(Board board, List<Move> moves) {
        List<Move> ordered = new ArrayList<>(moves);
        ordered.sort(Comparator.comparingInt((Move move) -> {
            Piece captured = board.getPiece(move.getTo());
            Piece attacker = board.getPiece(move.getFrom());
            return pieceValue(captured) * 10 - pieceValue(attacker);
        }).reversed());
        return ordered;
    }

    private int evaluate(Board board) {
        int score = 0;
        for (Square square : Square.values()) {
            if (square == Square.NONE) {
                continue;
            }
            Piece piece = board.getPiece(square);
            if (piece == Piece.NONE) {
                continue;
            }
            int value = pieceValue(piece);
            score += piece.getPieceSide() == Side.BLACK ? value : -value;
        }
        return score;
    }

    private int pieceValue(Piece piece) {
        if (piece == Piece.NONE) {
            return 0;
        }
        PieceType type = piece.getPieceType();
        if (type == PieceType.PAWN) return 100;
        if (type == PieceType.KNIGHT) return 320;
        if (type == PieceType.BISHOP) return 330;
        if (type == PieceType.ROOK) return 500;
        if (type == PieceType.QUEEN) return 900;
        return 20_000;
    }

    private GameState createState(Board board, List<String> moves, Side humanSide) {
        List<SquareState> squares = new ArrayList<>(64);
        for (int rank = 8; rank >= 1; rank--) {
            for (char file = 'a'; file <= 'h'; file++) {
                String name = "" + file + rank;
                Piece piece = board.getPiece(Square.valueOf(name.toUpperCase(Locale.ROOT)));
                squares.add(new SquareState(name, piece == Piece.NONE ? "" : piece.name().toLowerCase(Locale.ROOT)));
            }
        }
        List<String> legalMoves = board.legalMoves().stream()
                .map(move -> move.toString().toLowerCase(Locale.ROOT))
                .toList();
        boolean checkmate = board.isMated();
        boolean draw = !checkmate && board.isDraw();
        boolean over = checkmate || draw;
        String status;
        if (checkmate) {
            Side winner = board.getSideToMove() == Side.WHITE ? Side.BLACK : Side.WHITE;
            status = winner == humanSide ? "Checkmate — you win!" : "Checkmate — the computer wins.";
        } else if (draw) {
            status = "Draw game";
        } else if (board.isKingAttacked()) {
            status = board.getSideToMove() == humanSide ? "Check — your turn" : "Check — computer's turn";
        } else {
            status = board.getSideToMove() == humanSide ? "Your turn" : "Computer's turn";
        }
        return new GameState(squares, moves, legalMoves, status,
                board.getSideToMove().name().toLowerCase(Locale.ROOT),
                over, board.isKingAttacked(), materialForSide(board, Side.WHITE), materialForSide(board, Side.BLACK));
    }

    private int materialForSide(Board board, Side side) {
        int material = 0;
        for (Square square : Square.values()) {
            if (square == Square.NONE) {
                continue;
            }
            Piece piece = board.getPiece(square);
            if (piece != Piece.NONE && piece.getPieceSide() == side && piece.getPieceType() != PieceType.KING) {
                material += pieceValue(piece);
            }
        }
        return material;
    }

    private boolean isGameOver(Board board) {
        return board.isMated() || board.isDraw();
    }

    public record SquareState(String square, String piece) {
    }

    public record GameState(List<SquareState> board, List<String> moves, List<String> legalMoves,
                            String status, String turn, boolean gameOver, boolean check,
                            int whiteMaterial, int blackMaterial) {
    }
}