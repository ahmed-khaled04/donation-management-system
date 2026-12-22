package impacthub.command;

/** Represents the absence of an action as a null object for {@link Command}. */
public final class NoCommand implements Command {
    @Override
    public void execute() {
        // Intentionally does nothing.
    }

    @Override
    public void undo() {
        // Intentionally does nothing.
    }

    @Override
    public String getDescription() {
        return "No command";
    }
}
