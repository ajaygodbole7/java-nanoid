# Security policy

## Report a vulnerability

- Do not open a public issue for a security problem.
- Use GitHub private vulnerability reporting. Open the **Security** tab of this repository, then select **Report a vulnerability**.
- Tell us what you found, how to reproduce it, and the version or commit that you tested.
- You get an acknowledgement. You get a fix or an explanation before the problem becomes public.

## Supported versions

- The project is at version 0.1.0. It is not released yet.
- Only the latest commit on `main` gets fixes.

## What is a vulnerability

A vulnerability breaks a guarantee in [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md). Examples:

- IDs that are predictable or biased.
- Duplicate IDs from the default source after an AWS Lambda SnapStart restore.
- A `NullPointerException` or a hang from a public method.
- Random bytes that the library keeps between calls.

The items under "Not guaranteed" in that document are known limits. They are not vulnerabilities.
