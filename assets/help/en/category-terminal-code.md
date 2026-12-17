# Terminal and code

MDAuto category guide: 1 triggers, 8 actions, 1 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Terminal shared storage changed** (`terminal_storage_changed`) — Trigger — the macro runs as soon as this event occurs: Terminal shared storage changed. Configure it with: ready, not_ready, or empty for either.

## Actions

- **Shell command** (`shell`) — Add this action to make the macro do: Shell command. Parameter: Shell command. Second field: Optional: variable for output.
- **Python script** (`python`) — Add this action to make the macro do: Python script. Parameter: Python code. Second field: Optional: variable for output.
- **Javascript** (`javascript`) — Add this action to make the macro do: Javascript. Parameter: JavaScript code; final expression/return value is the result. setVariable(name,value) is available. Second field: Optional: variable for result.
- **Termux command** (`termux_command`) — Action — when the macro reaches this step it does: Termux command. Configure it with: Command for embedded Termux bootstrap. Second field: Optional: external to send to installed Termux; or variable name for output.
- **Root shell** (`root_shell`) — Runs this step in order: Root shell. Setup: Command to run via su (root). Second field: Optional: variable for output.
- **Shizuku shell** (`shizuku_shell`) — Add this action to make the macro do: Shizuku shell. Parameter: Command to run via Shizuku rish. Second field: Optional: variable for output.
- **Run Java code** (`java_code`) — Runs this step in order: Run Java code. Setup: Java source (class Main) or single-file code; needs JDK in terminal (pkg install openjdk). Second field: Optional: variable for output.
- **Terminal shared-storage setup** (`terminal_storage_setup`) — Action — when the macro reaches this step it does: Terminal shared-storage setup. Configure it with: setup, request (permission), all_files (settings), status, or remove (symlinks only). Second field: Optional: variable for status.

## Constraints

- **Terminal shared storage ready** (`shared_storage_ready`) — Add this constraint to allow the macro only when: Terminal shared storage ready. Parameter: Optional: off.

<!-- v8 item pages -->
## Item help pages

- [Terminal shared storage changed](items/trigger_terminal_storage_changed.md) (`trigger_terminal_storage_changed`)
- [Shell command](items/action_shell.md) (`action_shell`)
- [Python script](items/action_python.md) (`action_python`)
- [Javascript](items/action_javascript.md) (`action_javascript`)
- [Termux command](items/action_termux_command.md) (`action_termux_command`)
- [Root shell](items/action_root_shell.md) (`action_root_shell`)
- [Shizuku shell](items/action_shizuku_shell.md) (`action_shizuku_shell`)
- [Run Java code](items/action_java_code.md) (`action_java_code`)
- [Terminal shared-storage setup](items/action_terminal_storage_setup.md) (`action_terminal_storage_setup`)
- [Terminal shared storage ready](items/constraint_shared_storage_ready.md) (`constraint_shared_storage_ready`)
