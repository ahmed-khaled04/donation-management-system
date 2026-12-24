package impacthub.command;

import java.util.BitSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Groups commands into one action. Recovery tracks successful calls to child
 * commands. A child that throws may already have changed its receiver.
 */
public final class MacroCommand implements Command {
    private final List<Command> commands;
    private final BitSet pendingUndo = new BitSet();

    public MacroCommand(List<? extends Command> commands) {
        this.commands = List.copyOf(commands);
    }

    @Override
    public void execute() {
        if (!pendingUndo.isEmpty()) {
            throw new IllegalStateException("Undo the remaining macro commands before executing again");
        }

        try {
            for (int index = 0; index < commands.size(); index++) {
                commands.get(index).execute();
                pendingUndo.set(index);
            }
        } catch (RuntimeException executionFailure) {
            // Try every successful child even if an earlier rollback attempt fails.
            for (int index = pendingUndo.length() - 1; index >= 0; index = pendingUndo.previousSetBit(index - 1)) {
                try {
                    undoChild(index);
                } catch (RuntimeException rollbackFailure) {
                    if (rollbackFailure == executionFailure) {
                        executionFailure.addSuppressed(new IllegalStateException(
                                "Rollback of command " + (index + 1) + " threw the same exception as execution"));
                    } else {
                        executionFailure.addSuppressed(rollbackFailure);
                    }
                }
            }
            throw executionFailure;
        }
    }

    @Override
    public void undo() {
        // Stop on failure so a retry resumes in reverse order at the failed child.
        for (int index = pendingUndo.length() - 1; index >= 0; index = pendingUndo.previousSetBit(index - 1)) {
            undoChild(index);
        }
    }

    /** True when a failed rollback or undo left only some of the child commands applied. */
    public boolean isPartiallyApplied() {
        return !pendingUndo.isEmpty() && pendingUndo.cardinality() < commands.size();
    }

    @Override
    public String getDescription() {
        if (commands.isEmpty()) {
            return "Empty macro command";
        }
        return commands.stream()
                .map(Command::getDescription)
                .collect(Collectors.joining(", ", "Macro command (", ")"));
    }

    private void undoChild(int index) {
        commands.get(index).undo();
        pendingUndo.clear(index);
    }
}
