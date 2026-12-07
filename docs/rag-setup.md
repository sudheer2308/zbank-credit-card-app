# ZBank assistant: approved-document RAG

## Data boundary

The vector index is a separate PostgreSQL/pgvector database (`zbank-rag-db`). The ingestion endpoint reads **only filenames listed in `RAG_ALLOWED_FILES`** from `RAG_KNOWLEDGE_DIR`. Do not put customer records, application details, balances, transactions, card data, credentials, or personal information in the allowlisted documents. Those records are never queried by the RAG retriever. Customer-specific questions must continue through authenticated, owner-filtered ZBank service APIs.

For this feature, allowlisted document chunks and chat questions/replies are sent to OpenAI (Embeddings and Responses APIs). Do not enable RAG for private/internal material unless it has been separately reviewed and approved for that data flow.

## Local setup

1. Copy `.env.example` to `.env` if you have not already, and set `OPENAI_API_KEY` locally. Never commit `.env`.
2. Keep `RAG_ALLOWED_FILES=credit-card-faq.md` unless you have reviewed another public/help document and intentionally allowlisted its exact filename. Files are mounted read-only into the application container.
3. Start local dependencies with `docker compose up -d rag-db` (or use `./scripts/run-all.sh`, which starts pgvector along with Kafka and observability). The vector database listens on `localhost:5433`.
4. Start `application-service` and the gateway. Obtain an admin JWT from `POST /api/auth/token` using the admin demo credentials configured for your environment.
5. Index the approved files once, and again after editing an allowlisted file:

```bash
curl -X POST http://localhost:8080/api/assistant/knowledge/reindex \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

The endpoint requires `ROLE_ADMIN`; it does not accept arbitrary document content or paths. It skips unchanged documents. A response reports `indexedChunks` and `skippedSources`.

6. Log in as a customer and chat through the UI at `/assistant`, or call `POST /api/assistant/chat`. Replies include the approved source title and section when retrieval finds passages.

## API examples

`POST /api/assistant/chat` (customer or admin):

```json
{
  "messages": [
    {"role": "user", "content": "How do I report an unrecognized transaction?"}
  ]
}
```

Example response:

```json
{
  "reply": "Use the secure Report fraud form so the support team can review it. Do not send your card PIN or full card number in chat.",
  "action": "REPORT_FRAUD",
  "sources": [{"title": "credit card faq", "section": "Fraud and suspicious transactions"}]
}
```

The model can still be wrong. The assistant does not submit applications, make fraud/credit decisions, or claim that payments/card blocks have occurred.
