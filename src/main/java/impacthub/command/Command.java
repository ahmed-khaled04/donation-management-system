package impacthub.command;

/** Command pattern: one user action as an object that can be run and undone. Stub for Yousef. */
public interface Command {
    void execute();

    void undo();

    String getDescription();
}
