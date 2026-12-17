# Troubleshooting

Macro did not run?

1. Master automation switch on? Macro switched on?
2. Run log: a skipped entry names the failing constraint.
3. Battery optimisation can delay background triggers; exempt MDAuto if timing matters.
4. Permission-gated items (accessibility, notification access, usage, overlay) need their access granted.
5. Test-run the macro: if actions work manually, the trigger or a constraint is the issue; if not, read the action results.
6. Placeholders from templates (coordinates, package names, numbers) must be edited before use.
