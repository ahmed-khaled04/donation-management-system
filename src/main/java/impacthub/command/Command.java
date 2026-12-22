package impacthub.command;

/**
 * Encapsulates a user action that can be executed, undone, and executed again to redo it.
 * Implementations retain any state needed to undo the action.
 */
public interface Command {
    /** Performs the action and captures any state needed to undo this execution. */
    void execute();

    /** Reverses the effects of the most recent successful execution. */
    void undo();

    /** Returns a human-readable description of the action for command history. */
    String getDescription();
}
