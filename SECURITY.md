# Security policy

## Reporting a vulnerability

Please **don't open a public issue** for a security problem.

Report it privately through GitHub's private vulnerability reporting: open the repository's **Security**
tab and choose **Report a vulnerability**. Include what you found, how to reproduce it, and the version or
commit you tested.

You'll get an acknowledgement, and a fix or an explanation, before anything is made public.

## Supported versions

The project is at 0.1.0 and unreleased. Only the latest commit on `main` gets fixes.

## What counts

Anything that breaks a guarantee in [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md): predictable or biased
IDs, duplicate IDs from the default source after a snapshot restore on Linux, a
`NullPointerException` or hang from a public method, or random bytes kept between calls.

Items under "Not guaranteed" in that document are known limits, not vulnerabilities.
