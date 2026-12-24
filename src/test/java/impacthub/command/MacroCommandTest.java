package impacthub.command;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MacroCommandTest {
    private final List<String> calls = new ArrayList<>();
    private final CommandInvoker invoker = new CommandInvoker();

    @Test
    void invokerExecutesUndoesAndRedoesTheMacroAsOneHistoryEntry() {
        MacroCommand macro = new MacroCommand(List.of(
                new RecordingCommand("first"), new RecordingCommand("second"), new RecordingCommand("third")));
        invoker.setCommand(macro);

        invoker.executeCommand();
        assertEquals(List.of("execute first", "execute second", "execute third"), calls);
        assertEquals(List.of(macro), invoker.getHistory());

        calls.clear();
        assertTrue(invoker.undoButtonWasPushed());
        assertEquals(List.of("undo third", "undo second", "undo first"), calls);
        assertTrue(invoker.getHistory().isEmpty());
        assertFalse(invoker.undoButtonWasPushed());

        calls.clear();
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(List.of("execute first", "execute second", "execute third"), calls);
        assertEquals(List.of(macro), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());
    }

    @Test
    void emptyMacroCanBeExecutedUndoneAndRedone() {
        MacroCommand macro = new MacroCommand(List.of());

        assertDoesNotThrow(macro::undo);
        assertDoesNotThrow(macro::execute);
        assertDoesNotThrow(macro::undo);
        assertDoesNotThrow(macro::execute);
        assertEquals("Empty macro command", macro.getDescription());
    }

    @Test
    void macroKeepsItsOwnCopyAndDescribesTheChildAction() {
        List<Command> commands = new ArrayList<>(List.of(new RecordingCommand("Assign volunteer")));
        MacroCommand macro = new MacroCommand(commands);
        commands.set(0, new RecordingCommand("Log hours"));
        commands.add(new RecordingCommand("Change event date"));

        macro.execute();
        macro.undo();

        assertEquals(List.of("execute Assign volunteer", "undo Assign volunteer"), calls);
        assertEquals("Macro command (Assign volunteer)", macro.getDescription());
    }

    @Test
    void constructorRejectsNullListAndNullChildren() {
        assertThrows(NullPointerException.class, () -> new MacroCommand(null));

        List<Command> commands = new ArrayList<>();
        commands.add(new RecordingCommand("first"));
        commands.add(null);
        assertThrows(NullPointerException.class, () -> new MacroCommand(commands));
    }

    @Test
    void failedExecutionRollsBackSuccessfulChildrenAndAllowsRetry() {
        RecordingCommand third = new RecordingCommand("third");
        third.executeFailure = new IllegalArgumentException("Execution failed");
        MacroCommand macro = new MacroCommand(List.of(
                new RecordingCommand("first"), new RecordingCommand("second"), third, new RecordingCommand("fourth")));
        invoker.setCommand(macro);

        assertSame(third.executeFailure, assertThrows(IllegalArgumentException.class, invoker::executeCommand));
        assertEquals(List.of("execute first", "execute second", "execute third", "undo second", "undo first"), calls);
        assertTrue(invoker.getHistory().isEmpty());

        calls.clear();
        third.executeFailure = null;
        invoker.executeCommand();
        assertEquals(List.of("execute first", "execute second", "execute third", "execute fourth"), calls);
        assertEquals(List.of(macro), invoker.getHistory());
    }

    @Test
    void failedRollbackPreservesTheOriginalExceptionAndTracksOnlyRemainingChildren() {
        RecordingCommand first = new RecordingCommand("first");
        RecordingCommand third = new RecordingCommand("third");
        RecordingCommand fourth = new RecordingCommand("fourth");
        first.undoFailure = new IllegalStateException("First rollback failed");
        third.undoFailure = new IllegalStateException("Third rollback failed");
        fourth.executeFailure = new IllegalArgumentException("Execution failed");
        MacroCommand macro = new MacroCommand(List.of(first, new RecordingCommand("second"), third, fourth));

        RuntimeException thrown = assertThrows(IllegalArgumentException.class, macro::execute);

        assertSame(fourth.executeFailure, thrown);
        assertArrayEquals(new Throwable[]{third.undoFailure, first.undoFailure}, thrown.getSuppressed());
        assertEquals(List.of("execute first", "execute second", "execute third", "execute fourth",
                "undo third", "undo second", "undo first"), calls);

        calls.clear();
        assertThrows(IllegalStateException.class, macro::execute);
        third.undoFailure = null;
        first.undoFailure = null;
        macro.undo();
        assertEquals(List.of("undo third", "undo first"), calls);
    }

    @Test
    void rollbackCanReportAChildThrowingTheSameExceptionInstance() {
        RecordingCommand first = new RecordingCommand("first");
        RecordingCommand second = new RecordingCommand("second");
        RuntimeException failure = new IllegalStateException("Shared failure");
        first.undoFailure = failure;
        second.executeFailure = failure;
        MacroCommand macro = new MacroCommand(List.of(first, second));

        assertSame(failure, assertThrows(IllegalStateException.class, macro::execute));
        assertEquals(1, failure.getSuppressed().length);
        assertTrue(failure.getSuppressed()[0].getMessage().contains("Rollback of command 1"));
    }

    @Test
    void failedUndoKeepsTheMacroInHistoryAndRetriesFromTheFailedChild() {
        RecordingCommand second = new RecordingCommand("second");
        second.undoFailure = new IllegalStateException("Undo failed");
        MacroCommand macro = new MacroCommand(List.of(
                new RecordingCommand("first"), second, new RecordingCommand("third")));
        invoker.setCommand(macro);
        invoker.executeCommand();
        calls.clear();

        assertSame(second.undoFailure, assertThrows(IllegalStateException.class, invoker::undoButtonWasPushed));
        assertEquals(List.of("undo third", "undo second"), calls);
        assertEquals(List.of(macro), invoker.getHistory());
        assertFalse(invoker.redoButtonWasPushed());

        calls.clear();
        second.undoFailure = null;
        assertTrue(invoker.undoButtonWasPushed());
        assertEquals(List.of("undo second", "undo first"), calls);
        assertTrue(invoker.getHistory().isEmpty());

        calls.clear();
        assertTrue(invoker.redoButtonWasPushed());
        assertEquals(List.of("execute first", "execute second", "execute third"), calls);
        assertEquals(List.of(macro), invoker.getHistory());
    }

    private final class RecordingCommand implements Command {
        private final String description;
        private RuntimeException executeFailure;
        private RuntimeException undoFailure;

        private RecordingCommand(String description) {
            this.description = description;
        }

        @Override
        public void execute() {
            calls.add("execute " + description);
            if (executeFailure != null) {
                throw executeFailure;
            }
        }

        @Override
        public void undo() {
            calls.add("undo " + description);
            if (undoFailure != null) {
                throw undoFailure;
            }
        }

        @Override
        public String getDescription() {
            return description;
        }
    }
}
