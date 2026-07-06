# Frontend Security Guidelines

- Never commit secrets (API keys, private tokens) to the repository.
- Use secure, short-lived tokens; prefer HttpOnly cookies for authentication where possible.
- Do not store sensitive data in localStorage/sessionStorage unless encrypted and absolutely necessary.
- Sanitize any HTML content rendered from user input; use libraries like DOMPurify when rendering HTML.
- Validate inputs on the client for UX only; always enforce validation on the server.
- Set appropriate Content Security Policy (CSP) headers from the server to mitigate XSS.
- Enforce HTTPS for all API calls; ensure `fetch`/axios uses `https://` in production.
- Limit third-party scripts and run a review for each external dependency.
- Rotate tokens and secrets regularly; do not hardcode any credentials in the codebase.

