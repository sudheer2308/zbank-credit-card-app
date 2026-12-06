# Z Bank UI

React 18 + TypeScript + Vite. See the root README for the full run/test guide.

```bash
npm install
npm run dev      # http://localhost:5173 – proxies /api/* to :8081 (application-service) and :8083 (card-service)
npm test         # Vitest + Testing Library
npm run build    # type-check + production bundle in dist/
```
Override backend URLs with `APPLICATION_SERVICE_URL` and `CARD_SERVICE_URL`.
The JWT is kept in `sessionStorage` (cleared when the tab closes) and sent as a Bearer token.
To serve `dist/` from a different origin than the APIs you would need CORS on the services or a reverse proxy.
