# Windows development

Use the [repository README](../../README.md) for the existing native
PowerShell setup: Docker infrastructure, JDK 25, Python 3.12 and Node 24.
The scripts in `scripts/local-dev/*.ps1` remain supported operational tools.

The Docker setup can also be generated with
`python scripts/local-dev/setup-local.py`; follow the
[Docker setup guide](macos.md) using Windows-compatible paths and shell syntax.
Choose either the native application processes or the Compose application
services for a session so their ports do not conflict.

Verification commands are maintained in [TESTING.md](../TESTING.md).
