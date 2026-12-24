package impacthub.command;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandInvokerTest {
    private final CommandInvoker invoker = new CommandInvoker();

    @Test
    void successfulExecutionPerformsTheActionRecordsItAndResetsSelection() {
        CountingCommand command = new CountingCommand();

        execute(command);
        assertEquals(1, command.value);
        assertEquals(List.of(command), invoker.getHistory());

        invoker.executeCommand();
        assertEquals(1, command.value);
        assertEquals(List.of(command), invoker.getHistory());
    }

    @Test
    void defaultSelectionLeavesBothHistoriesEmpty() {
        assertFalse(invoker.undoButtonWasPushed());
        assertFalse(invoker.redoButtonWasPushed());

        invoker.executeCommand();

        assertTrue(invoker.getHistory().isEmpty());
        assertFalse(invoker.undoButtonWasPushed());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void noCommandCanBeExecutedAndUndoneDirectly() {
        Command command = new NoCommand();

        assertDoesNotThrow(command::execute);
        assertDoesNotThrow(command::undo);
        assertFalse(command.getDescription().isBlank());
    }

    @Test
    void explicitNoCommandPreservesUndoAndRedoHistory() {
        CountingCommand first = new CountingCommand();
        CountingCommand second = new CountingCommand();
        execute(first);
        execute(second);
        assertTrue(invoker.undoButtonWasPushed());

        execute(new NoCommand());

        assertEquals(List.of(first), invoker.getHistory());
        assertEquals(0, second.value);
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(1, second.value);
        assertEquals(List.of(second, first), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void nullSelectionReplacesAQueuedCommandWithoutExecutingIt() {
        CountingCommand queued = new CountingCommand();
        invoker.setCommand(queued);

        execute(null);

        assertEquals(0, queued.value);
        assertTrue(invoker.getHistory().isEmpty());
    }

    @Test
    void undoReversesCommandsInLifoOrderAndRedoReappliesThemInOrder() {
        CountingCommand first = new CountingCommand();
        CountingCommand second = new CountingCommand();
        execute(first);
        execute(second);

        assertTrue(invoker.undoButtonWasPushed());
        assertEquals(0, second.value);
        assertEquals(1, first.value);
        assertTrue(invoker.undoButtonWasPushed());
        assertEquals(0, first.value);
        assertFalse(invoker.undoButtonWasPushed());

        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(1, first.value);
        assertEquals(0, second.value);
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(1, second.value);
        assertEquals(List.of(second, first), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void executingANewCommandClearsRedoHistory() {
        CountingCommand original = new CountingCommand();
        CountingCommand replacement = new CountingCommand();
        execute(original);
        assertTrue(invoker.undoButtonWasPushed());

        execute(replacement);

        assertFalse(invoker.redoButtonWasPushed());
        assertEquals(0, original.value);
        assertEquals(List.of(replacement), invoker.getHistory());
    }

    @Test
    void failedExecutionPropagatesTheExceptionAndPreservesBothHistories() {
        CountingCommand first = new CountingCommand();
        CountingCommand second = new CountingCommand();
        execute(first);
        execute(second);
        assertTrue(invoker.undoButtonWasPushed());
        CountingCommand failing = new CountingCommand();
        failing.executeFailure = new IllegalArgumentException("Execution failed");
        invoker.setCommand(failing);

        assertSame(failing.executeFailure, assertThrows(IllegalArgumentException.class, invoker::executeCommand));

        assertEquals(List.of(first), invoker.getHistory());
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(List.of(second, first), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void failedUndoPreservesBothHistoriesAndAllowsRetry() {
        CountingCommand first = new CountingCommand();
        CountingCommand second = new CountingCommand();
        execute(first);
        execute(second);
        assertTrue(invoker.undoButtonWasPushed());
        first.undoFailure = new IllegalStateException("Undo failed");

        assertSame(first.undoFailure, assertThrows(IllegalStateException.class, invoker::undoButtonWasPushed));
        assertEquals(List.of(first), invoker.getHistory());
        assertEquals(1, first.value);

        first.undoFailure = null;
        assertTrue(invoker.undoButtonWasPushed());
        assertEquals(0, first.value);
        assertTrue(invoker.getHistory().isEmpty());

        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(List.of(first), invoker.getHistory());
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(List.of(second, first), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void failedRedoPreservesBothHistoriesAndAllowsRetry() {
        CountingCommand first = new CountingCommand();
        CountingCommand second = new CountingCommand();
        CountingCommand third = new CountingCommand();
        execute(first);
        execute(second);
        execute(third);
        assertTrue(invoker.undoButtonWasPushed());
        assertTrue(invoker.undoButtonWasPushed());
        second.executeFailure = new IllegalArgumentException("Redo failed");

        assertSame(second.executeFailure, assertThrows(IllegalArgumentException.class, invoker::redoButtonWasPushed));
        assertEquals(List.of(first), invoker.getHistory());
        assertEquals(0, second.value);

        second.executeFailure = null;
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(1, second.value);
        assertEquals(List.of(second, first), invoker.getHistory());
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(List.of(third, second, first), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void aCommandThatCannotBeUndoneCanBeSkippedToReachOlderOnes() {
        CommandInvoker invoker = new CommandInvoker();
        assertFalse(invoker.skipUndo());
        List<String> undone = new ArrayList<>();
        Command older = new Command() {
            @Override public void execute() { }
            @Override public void undo() { undone.add("older"); }
            @Override public String getDescription() { return "older"; }
        };
        Command stuck = new Command() {
            @Override public void execute() { }
            @Override public void undo() { throw new IllegalStateException("stuck"); }
            @Override public String getDescription() { return "stuck"; }
        };
        invoker.setCommand(older);
        invoker.executeCommand();
        invoker.setCommand(stuck);
        invoker.executeCommand();
        assertThrows(IllegalStateException.class, invoker::undoButtonWasPushed);

        assertTrue(invoker.skipUndo());
        assertTrue(invoker.undoButtonWasPushed());

        assertEquals(List.of("older"), undone);
    }

    @Test
    void historyReturnsADefensiveCopyInMostRecentFirstOrder() {
        CountingCommand first = new CountingCommand();
        CountingCommand second = new CountingCommand();
        execute(first);
        execute(second);

        List<Command> history = invoker.getHistory();
        assertEquals(List.of(second, first), history);
        history.clear();

        assertEquals(List.of(second, first), invoker.getHistory());
        assertTrue(invoker.undoButtonWasPushed());
        assertEquals(0, second.value);
        assertEquals(List.of(first), invoker.getHistory());
    }

    private void execute(Command command) {
        invoker.setCommand(command);
        invoker.executeCommand();
    }

    private static final class CountingCommand implements Command {
        private int value;
        private RuntimeException executeFailure;
        private RuntimeException undoFailure;

        @Override
        public void execute() {
            if (executeFailure != null) {
                throw executeFailure;
            }
            value++;
        }

        @Override
        public void undo() {
            if (undoFailure != null) {
                throw undoFailure;
            }
            value--;
        }

        @Override
        public String getDescription() {
            return "Counting command";
        }
    }
}
