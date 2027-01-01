# Auction Marketplace API — Bruno CLI Seed Collection

This collection seeds users, roles, categories, batch products/listings (via Spring Batch `POST /api/v1/products/batch`), and a sample buyer flow.

## Prerequisites

1. Install Bruno CLI:
   ```bash
   npm install -g @usebruno/cli
   ```
2. Start PostgreSQL, run Flyway migrations, and start the Spring Boot app on `http://localhost:8080`.
3. Ensure Spring Batch metadata tables exist (for local dev you can pass `--spring.batch.jdbc.initialize-schema=always`).

## Run Order

Run from the `bruno/` directory:

```bash
cd bruno

# 1. Register admin, seller, and buyer users (all start as BUYER)
bru run 01-auth/01-register-admin.bru --env local
bru run 01-auth/02-register-seller.bru --env local
bru run 01-auth/03-register-buyer.bru --env local

# 2. Promote admin_seed to ADMIN (one-time DB step since API only promotes BUYER/SELLER)
psql "$DB_URL" -c "UPDATE users SET role_id = (SELECT id FROM roles WHERE code = 'ADMIN') WHERE username = 'admin_seed';"

# 3. Log in to capture JWT tokens into the local environment
bru run 01-auth/04-login-admin.bru --env local
bru run 01-auth/05-login-seller.bru --env local
bru run 01-auth/06-login-buyer.bru --env local

# 4. Promote seller_seed to SELLER via the Admin API
bru run 02-admin --env local

# 5. Re-login seller so the JWT includes ROLE_SELLER
bru run 01-auth/05-login-seller.bru --env local

# 6. Create categories
bru run 03-categories --env local

# 7. Run Spring Batch product & auction listing creation
bru run 04-batch-products --env local

# 8. Exercise buyer flow (address, watchlist, bid, notifications, bid history)
bru run 05-buyer-flow --env local
```

> **Note on `bru run` env persistence:** Bruno CLI does not overwrite `environments/local.bru` by default; if running separate `bru run` invocations, pass `--env-var key=val` or run the entire collection in one command once `admin_seed` is promoted (e.g. `bru run --env local`). Alternatively, open `bruno/` in the Bruno desktop app and run folders in order.
