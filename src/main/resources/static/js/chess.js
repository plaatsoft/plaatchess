const boardElement = document.querySelector("#chess-board");
const moveHistoryElement = document.querySelector("#move-history");
const state = { board: [], moves: [], legalMoves: [], selected: null, difficulty: 2, humanColor: "white", turn: "white", busy: false, gameOver: false };

const symbols = {
    white_king: "♚", white_queen: "♛", white_rook: "♜", white_bishop: "♝", white_knight: "♞", white_pawn: "♟",
    black_king: "♚", black_queen: "♛", black_rook: "♜", black_bishop: "♝", black_knight: "♞", black_pawn: "♟"
};

const levelDescriptions = {
    1: ["Beginner", "A relaxed opponent that picks a legal move."],
    2: ["Club player", "A balanced game with a little look-ahead."],
    3: ["Challenging", "Thinks several moves ahead and looks for tactics."],
    4: ["Expert", "Searches deeper to spot longer tactical sequences."],
    5: ["Master", "Uses the deepest search for its strongest play."]
};

function showError(message) {
    document.querySelector("#game-status").textContent = message;
    document.querySelector("#status-icon").textContent = "!";
}

async function loadGame() {
    if (state.busy) return;
    state.busy = true;
    state.humanColor = document.querySelector("#human-color").value;
    state.moves = [];
    state.selected = null;
    state.gameOver = false;
    state.turn = "white";
    updateBoardOrientation();
    updatePlayerLabels();
    updateActionButtons();
    try {
        const response = await fetch(`/api/game?humanColor=${state.humanColor}`);
        if (!response.ok) throw new Error("Could not start a new game.");
        const game = await response.json();
        render(game);
        if (!game.gameOver && game.turn !== state.humanColor) {
            document.querySelector("#game-status").textContent = "The computer is making the opening move…";
            await new Promise(resolve => setTimeout(resolve, 500));
            await requestComputerMove(state.difficulty);
        }
    } catch (error) {
        showError(error.message);
    } finally {
        state.busy = false;
        updateActionButtons();
    }
}

async function play(move) {
    if (state.busy || state.gameOver) return;
    state.busy = true;
    updateActionButtons();
    state.selected = null;
    const difficulty = state.difficulty;
    renderBoard();
    document.querySelector("#game-status").textContent = "The computer is thinking…";
    document.querySelector("#your-turn").hidden = true;
    document.querySelector("#opponent-turn").hidden = false;
    try {
        const response = await fetch("/api/game/move", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ moves: state.moves, move, humanColor: state.humanColor })
        });
        const playerResult = await response.json();
        if (!response.ok) throw new Error(playerResult.error || "That move could not be played.");
        render(playerResult);
        await animateMove(playerResult.moves.at(-1));
        if (!playerResult.gameOver) {
            document.querySelector("#game-status").textContent = "The computer is thinking…";
            await new Promise(resolve => setTimeout(resolve, 500));

            await requestComputerMove(difficulty);
        }
    } catch (error) {
        showError(error.message);
        updateTurnIndicators();
    } finally {
        state.busy = false;
        updateActionButtons();
    }
}

async function requestComputerMove(difficulty) {
    const previousMoveCount = state.moves.length;
    const response = await fetch("/api/game/computer-move", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ moves: state.moves, difficulty, humanColor: state.humanColor })
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error || "The computer could not move.");
    render(result);
    if (result.moves.length > previousMoveCount) {
        await animateMove(result.moves[previousMoveCount]);
    }
}

async function undoTurn() {
    if (state.busy || !state.moves.length) return;
    state.busy = true;
    state.selected = null;
    updateActionButtons();
    renderBoard();
    document.querySelector("#game-status").textContent = "Undoing your last turn…";
    try {
        const response = await fetch("/api/game/undo", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ moves: state.moves, humanColor: state.humanColor })
        });
        const result = await response.json();
        if (!response.ok) throw new Error(result.error || "That turn could not be undone.");
        render(result);
    } catch (error) {
        showError(error.message);
    } finally {
        state.busy = false;
        updateActionButtons();
    }
}

function render(game) {
    state.board = game.board;
    state.moves = game.moves;
    state.legalMoves = game.legalMoves;
    state.gameOver = game.gameOver;
    state.turn = game.turn;
    renderBoard(game.board);
    renderHistory(game.moves);
    renderScore(game.whiteMaterial, game.blackMaterial);
    document.querySelector("#game-status").textContent = game.status;
    document.querySelector("#status-icon").textContent = game.gameOver ? (game.status.startsWith("Draw") ? "½" : "♜") : (game.check ? "!" : "♙");
    updateTurnIndicators();
    document.querySelector("#status-indicator").classList.toggle("is-active", !game.gameOver);
}

function updateActionButtons() {
    document.querySelector("#new-game").disabled = state.busy;
    document.querySelector("#human-color").disabled = state.busy;
    document.querySelector("#undo-turn").disabled = state.busy || state.moves.length <= (state.humanColor === "white" ? 0 : 1);
}

function updateTurnIndicators() {
    const humanTurn = state.turn === state.humanColor && !state.gameOver;
    document.querySelector("#your-turn").hidden = !humanTurn;
    document.querySelector("#opponent-turn").hidden = state.gameOver || humanTurn;
}

function updatePlayerLabels() {
    const humanStarts = state.humanColor === "white";
    document.querySelector("#human-color-caption").textContent = `${humanStarts ? "White" : "Black"} · plays ${humanStarts ? "first" : "second"}`;
    const [level] = levelDescriptions[state.difficulty];
    document.querySelector("#opponent-level-caption").textContent = `${level} · plays ${humanStarts ? "second" : "first"}`;
}

function updateBoardOrientation() {
    const ranks = state.humanColor === "white" ? [8, 7, 6, 5, 4, 3, 2, 1] : [1, 2, 3, 4, 5, 6, 7, 8];
    const files = state.humanColor === "white" ? ["a", "b", "c", "d", "e", "f", "g", "h"] : ["h", "g", "f", "e", "d", "c", "b", "a"];
    document.querySelectorAll(".ranks span").forEach((element, index) => element.textContent = ranks[index]);
    document.querySelectorAll(".files span").forEach((element, index) => element.textContent = files[index]);
}

function renderScore(whiteMaterial, blackMaterial) {
    const totalMaterial = whiteMaterial + blackMaterial;
    const humanMaterial = state.humanColor === "white" ? whiteMaterial : blackMaterial;
    const computerMaterial = state.humanColor === "white" ? blackMaterial : whiteMaterial;
    const humanPercent = totalMaterial === 0 ? 50 : Math.round(humanMaterial / totalMaterial * 100);
    const computerPercent = 100 - humanPercent;
    const advantage = Math.abs(humanMaterial - computerMaterial) / 100;
    const score = advantage === 0 ? "Even" : `${humanMaterial > computerMaterial ? "You" : "Computer"} +${advantage.toFixed(1)}`;

    document.querySelector("#score-human-fill").style.width = `${humanPercent}%`;
    document.querySelector("#score-computer-fill").style.width = `${computerPercent}%`;
    document.querySelector("#position-score").textContent = score;
    const meter = document.querySelector("#score-meter");
    meter.setAttribute("aria-valuenow", humanPercent);
    meter.setAttribute("aria-valuetext", `${score} material advantage. You ${humanPercent}%, Computer ${computerPercent}%.`);
}

function renderBoard(squares = state.board) {
    const pieces = new Map(squares.map(square => [square.square, square.piece]));
    const lastMove = state.moves.at(-1);
    const marked = lastMove ? [lastMove.slice(0, 2), lastMove.slice(2, 4)] : [];
    boardElement.replaceChildren();

    const ranks = state.humanColor === "white" ? [8, 7, 6, 5, 4, 3, 2, 1] : [1, 2, 3, 4, 5, 6, 7, 8];
    const files = state.humanColor === "white" ? [0, 1, 2, 3, 4, 5, 6, 7] : [7, 6, 5, 4, 3, 2, 1, 0];
    for (const rank of ranks) {
        for (const file of files) {
            const squareName = `${String.fromCharCode(97 + file)}${rank}`;
            const square = document.createElement("button");
            square.type = "button";
            square.className = `square ${(rank + file) % 2 === 0 ? "light" : "dark"}`;
            square.setAttribute("role", "gridcell");
            square.setAttribute("aria-label", `${squareName}${pieces.get(squareName) ? ` ${pieces.get(squareName).replace("_", " ")}` : " empty"}`);
            square.dataset.square = squareName;
            if (marked.includes(squareName)) square.classList.add("last-move");
            if (state.selected === squareName) square.classList.add("selected");
            if (state.legalMoves.some(move => move.startsWith(state.selected || "_") && move.slice(2, 4) === squareName)) {
                square.classList.add(pieces.get(squareName) ? "capture-target" : "legal-target");
            }
            const piece = pieces.get(squareName);
            if (piece) {
                const pieceElement = document.createElement("span");
                pieceElement.className = `piece ${piece.startsWith("white") ? "white-piece" : "black-piece"}`;
                pieceElement.textContent = symbols[piece] || "";
                square.append(pieceElement);
            }
            square.addEventListener("click", () => onSquareClick(squareName, pieces));
            boardElement.append(square);
        }
    }
}

async function animateMove(move) {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;

    const from = boardElement.querySelector(`[data-square="${move.slice(0, 2)}"]`);
    const to = boardElement.querySelector(`[data-square="${move.slice(2, 4)}"]`);
    const destinationPiece = to?.querySelector(".piece");
    if (!from || !to || !destinationPiece) return;

    const boardRect = boardElement.getBoundingClientRect();
    const fromRect = from.getBoundingClientRect();
    const toRect = to.getBoundingClientRect();
    const piece = destinationPiece.cloneNode(true);
    piece.classList.add("animated-move-piece");
    piece.setAttribute("aria-hidden", "true");
    piece.style.width = `${fromRect.width}px`;
    piece.style.height = `${fromRect.height}px`;
    piece.style.left = `${fromRect.left - boardRect.left}px`;
    piece.style.top = `${fromRect.top - boardRect.top}px`;
    destinationPiece.style.visibility = "hidden";
    boardElement.append(piece);

    try {
        await new Promise(requestAnimationFrame);
        const deltaX = toRect.left - fromRect.left;
        const deltaY = toRect.top - fromRect.top;
        await piece.animate([
            { transform: "translate(0, 0) scale(1)" },
            { transform: `translate(${deltaX / 2}px, ${deltaY / 2}px) scale(1.14)`, offset: 0.5 },
            { transform: `translate(${deltaX}px, ${deltaY}px) scale(1)` }
        ], { duration: 480, easing: "ease-in-out" }).finished.catch(() => {});
    } finally {
        piece.remove();
        destinationPiece.style.visibility = "";
    }
}

function onSquareClick(square, pieces) {
    if (state.busy || state.gameOver) return;
    if (state.selected) {
        const possibleMoves = state.legalMoves.filter(move => move.startsWith(state.selected) && move.slice(2, 4) === square);
        if (possibleMoves.length) {
            const move = possibleMoves.find(candidate => candidate.endsWith("q")) || possibleMoves[0];
            play(move);
            return;
        }
    }

    const piece = pieces.get(square);
    if (state.turn === state.humanColor && piece && piece.startsWith(`${state.humanColor}_`) && state.legalMoves.some(move => move.startsWith(square))) {
        state.selected = square;
    } else {
        state.selected = null;
    }
    renderBoard(Array.from(pieces, ([name, value]) => ({ square: name, piece: value })));
}

function renderHistory(moves) {
    const turns = [];
    for (let index = 0; index < moves.length; index += 2) {
        turns.push({ number: Math.floor(index / 2) + 1, white: moves[index], black: moves[index + 1] });
    }
    const totalTurns = Math.ceil(moves.length / 2);
    document.querySelector("#move-count").textContent = totalTurns > 5 ? `Last 5 of ${totalTurns} turns` : `${totalTurns} ${totalTurns === 1 ? "turn" : "turns"}`;
    moveHistoryElement.replaceChildren();
    if (!turns.length) {
        const empty = document.createElement("p");
        empty.className = "empty-history";
        empty.textContent = "Your first move is waiting.";
        moveHistoryElement.append(empty);
        return;
    }
    const table = document.createElement("table");
    table.setAttribute("aria-label", "Moves played in this game");
    const body = document.createElement("tbody");
    for (const turn of turns.slice(-5)) {
        const row = document.createElement("tr");
        const number = document.createElement("th");
        number.scope = "row";
        number.textContent = `${turn.number}.`;
        const white = document.createElement("td");
        white.textContent = formatMove(turn.white);
        const black = document.createElement("td");
        black.textContent = turn.black ? formatMove(turn.black) : "…";
        row.append(number, white, black);
        body.append(row);
    }
    table.append(body);
    moveHistoryElement.append(table);
    moveHistoryElement.scrollTop = moveHistoryElement.scrollHeight;
}

function formatMove(move) {
    return `${move.slice(0, 2)} → ${move.slice(2, 4)}${move.length === 5 ? `=${move[4].toUpperCase()}` : ""}`;
}

document.querySelector("#difficulty").addEventListener("change", event => {
    state.difficulty = Number(event.target.value);
    const [name, description] = levelDescriptions[state.difficulty];
    document.querySelector("#opponent-level-caption").textContent = `${name} · plays ${state.humanColor === "white" ? "second" : "first"}`;
    document.querySelector("#difficulty-hint").textContent = description;
});

document.querySelector("#difficulty").dispatchEvent(new Event("change"));
document.querySelector("#new-game").addEventListener("click", loadGame);
document.querySelector("#undo-turn").addEventListener("click", undoTurn);
loadGame();