# The sandbox API's problems

Every error that the sandbox API returns has the same body: RFC 9457's problem details. The service serves this page
at `/docs/problems.md`, so it matches the version that runs, and it works without the internet.

- `type` names the problem with a tag URI that never changes, such as
  `tag:strgm-ai.com,2026:agent-sandbox:problem:control-unavailable`. Its last part is a section below.
- `code` names the same problem for a program, such as `CONTROL_UNAVAILABLE`.
- `title` never changes from one occurrence to the next. `detail` says what went wrong this time. It never holds a
  file's content or an environment value.
- `field` names the field, parameter or header that the request got wrong, when one is to blame.

A new code may arrive in a minor version. A client treats a code that it doesn't know by its HTTP status.

## 400: the request is wrong

### invalid-request

Code `INVALID_REQUEST`. The request breaks one of the document's rules:
- a field's value is outside its rules, or a field is unknown;
- the body can't be read;
- a parameter has the wrong type;
- a parameter or a header is missing.

Fix the request before sending it again.

### digest-mismatch

Code `DIGEST_MISMATCH`. An uploaded archive doesn't match the digest in its `Repr-Digest` header. The archive may have
been cut short on the way. Send it again.

### archive-refused

Code `ARCHIVE_REFUSED`. An archive, for the workspace or for the read-only files, holds an entry that the workspace's
rules refuse:
- a hard link, a device, a FIFO or a socket;
- a setuid or setgid file;
- a path that leaves the workspace, or a link whose target leaves it.

The service checks every entry before it writes any, so nothing was written.

### path-outside-workspace

Code `PATH_OUTSIDE_WORKSPACE`. A path's resolution, links included, leaves the workspace.

## 401 and 403: the key

### unauthorized

Code `UNAUTHORIZED`. The request has no key, or a key that doesn't work. Send a service key, or a sandbox key, as a
bearer token.

### forbidden

Code `FORBIDDEN`. The key works, but not for this request. A sandbox key can only run, read and stop commands, and read
and write files, in its own sandbox.

## 404: nothing has this id or path

### sandbox-not-found

Code `SANDBOX_NOT_FOUND`. The calling client has no sandbox with this id. Another client's sandbox answers this way
too.

### command-not-found

Code `COMMAND_NOT_FOUND`. The sandbox has no command with this id.

### sandbox-key-not-found

Code `SANDBOX_KEY_NOT_FOUND`. The sandbox has no key with this id.

### file-not-found

Code `FILE_NOT_FOUND`. The workspace has no regular file at this path.

### not-found

Code `NOT_FOUND`. The API has no such path.

## 405, 406 and 415: the method and the media types

### method-not-allowed

Code `METHOD_NOT_ALLOWED`. The path exists, but not with this HTTP method.

### not-acceptable

Code `NOT_ACCEPTABLE`. The request's `Accept` header allows none of the operation's media types.

### unsupported-media-type

Code `UNSUPPORTED_MEDIA_TYPE`. The body's media type isn't the one that the operation takes.

## 408: the body stopped

### request-timeout

Code `REQUEST_TIMEOUT`. No byte of the request's body arrived within the service's idle time, or the whole body didn't
arrive within the time for one request body. The API's overview defines both. The service closed the connection, and
the request changed nothing. If the body stopped, send the request again. If the whole body took too long, a repeat
over the same link takes as long. Send a smaller body, or ask the operator for a longer time.

## 409: not now

### sandbox-not-ready

Code `SANDBOX_NOT_READY`. The sandbox isn't in a state that takes the request. A sandbox runs commands and takes files
only while it's `READY`. Its workspace stays readable while it's `STOPPED` or `FAILED`, until it's removed.

### commands-running

Code `COMMANDS_RUNNING`. A command is still running, so the whole workspace can't be replaced or taken now. Stop the
sandbox, or wait for its commands to end.

### read-only-files-not-requested

Code `READ_ONLY_FILES_NOT_REQUESTED`. The sandbox's request named no read-only places, so it has no place for the
files, whatever `place` says. Start a sandbox with `read_only_places`, or with `read_only_files` set to `true`.

### commands-started

Code `COMMANDS_STARTED`. A command has already started in the sandbox, so read-only files can't be placed any more.
A process left by an earlier command could act on them. Place them before the first command, in a new sandbox.

### read-only-place-unknown

Code `READ_ONLY_PLACE_UNKNOWN`. The upload's `place` names no read-only place that the sandbox's request named. Or
the sandbox has several places, and the upload named none. Name one of the sandbox's places, as its
`read_only_places` lists them.

### read-only-files-missing

Code `READ_ONLY_FILES_MISSING`. A read-only place that the sandbox's request named has no archive yet, so no command
can start. Otherwise a command could run without the files that it relies on, such as a comparison without the
golden results. Place an archive at each place, then start the command.

### read-only-files-present

Code `READ_ONLY_FILES_PRESENT`. The place already has other read-only files, which never change. A repeat with the
same archive succeeds instead. A place takes one archive. Use another place, or a new sandbox, for other files.

### idempotency-key-in-use

Code `IDEMPOTENCY_KEY_IN_USE`. A request with the same idempotency key hasn't finished yet. Wait, then send it again.

## 413: too large

### payload-too-large

Code `PAYLOAD_TOO_LARGE`. The body is larger than the operation allows: 64 MiB for a file, or the sandbox's disk limit
for an archive.

## 422: valid, but not possible

### idempotency-key-reused

Code `IDEMPOTENCY_KEY_REUSED`. The idempotency key came before with another body. A retry must send the same body as
the first request. A new request needs a new key.

### control-unavailable

Code `CONTROL_UNAVAILABLE`. The service can't apply one of the requested controls on this machine: the network
allowlist, or a limit on CPU, memory, disk, time or processes. So the sandbox doesn't start. It never runs with fewer
controls than its request asked for. `field` names the control.

### limit-too-high

Code `LIMIT_TOO_HIGH`. A limit is above the machine's total, or above the service's configured maximum. Ask for less.
Waiting won't help.

### command-cannot-start

Code `COMMAND_CANNOT_START`. The command's program, or its working directory, doesn't exist in the sandbox. A
program given by a bare name, such as `gradle`, is searched for in the directories of `PATH`: the command's own, or
else the image's. An image without a `PATH` finds no program by a bare name.

## 429: too many

### too-many-commands

Code `TOO_MANY_COMMANDS`. The sandbox already runs 16 commands. Try again after the seconds that the `Retry-After`
header gives.

### rate-limited

Code `RATE_LIMITED`. The caller sends requests too fast, or the caller's sandbox key has too many waits or bodies
open. A request with a working key counts only against that key. Requests without a working key share one limit of
their own. So a key guesser, such as an agent's code, can't use up a client's limit. It can still hold the 16
connections of its own sandbox port. Try again after the seconds that the `Retry-After` header gives.

## 431: the headers are too large

### request-headers-too-large

Code `REQUEST_HEADERS_TOO_LARGE`. The request's line and headers hold more than 16 KiB. The service refused the
request before it read the body, and closed the connection. Send fewer or shorter headers.

## 500 and 503: the service

### internal-error

Code `INTERNAL_ERROR`. Something failed that the service didn't expect. The service logs the cause, and the response
leaks none of its details.

### no-capacity

Code `NO_CAPACITY`. The machine has no room for another sandbox now, or no sandbox port is free. Try again after the
seconds that the `Retry-After` header gives, or remove a sandbox that's no longer needed.

### runtime-unavailable

Code `RUNTIME_UNAVAILABLE`. The runtime that runs sandboxes, such as Docker, doesn't answer. Try again after the
seconds that the `Retry-After` header gives.
