# The sandbox API's problems

Every error that the sandbox API returns has the same body: RFC 9457's problem details. Its `type` links to a section
of this page, and its `code` names the section for a program. When the request is to blame, `field` names the field,
parameter or header that it got wrong.

## Invalid request

`400`, code `INVALID_REQUEST`. A field breaks the document's rules, the body can't be read, a parameter has the wrong
type, or a parameter or header is missing. A file's path that leaves the workspace is refused this way too. Fix the
request before sending it again.

## Digest mismatch

`400`, code `DIGEST_MISMATCH`. An uploaded archive doesn't match the digest in its `Repr-Digest` header. The archive
may have been cut short on the way. Send it again.

## Unauthorized

`401`, code `UNAUTHORIZED`. The request has no key, or a key that doesn't work. Send the service key, or a sandbox key,
as a bearer token.

## Forbidden

`403`, code `FORBIDDEN`. The key works, but not for this request. A sandbox key can only run commands and read and
write files in its own sandbox.

## Not found

`404`, code `NOT_FOUND`. No sandbox, command, key or file has this id or path. An unknown path in the API is refused
this way too.

## Method not allowed

`405`, code `METHOD_NOT_ALLOWED`. The path exists, but not with this HTTP method.

## Idempotency key reused

`409`, code `IDEMPOTENCY_KEY_REUSED`. The idempotency key came before with another body. A retry must send the same body
as the first request. A new request needs a new key.

## Sandbox not ready

`409`, code `SANDBOX_NOT_READY`. The sandbox isn't `READY`. It's still `STARTING`, or it has `STOPPED` or `FAILED`. Wait
until it's `READY`, or start a new sandbox.

## Control unavailable

`422`, code `CONTROL_UNAVAILABLE`. The service can't apply one of the requested controls on this machine: the network
allowlist, or a limit on CPU, memory, disk or time. So the sandbox doesn't start. It never runs with fewer controls
than its request asked for. `field` names the control.

## No capacity

`503`, code `NO_CAPACITY`. The machine has no room for another sandbox now. Try again after the seconds that the
`Retry-After` header gives, or remove a sandbox that's no longer needed.

## Internal error

`500`, code `INTERNAL_ERROR`. Something failed that the service didn't expect. The service logs the cause, and the
response leaks none of its details.
