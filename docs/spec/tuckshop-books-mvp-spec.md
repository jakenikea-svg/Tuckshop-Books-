# Tuckshop Books --- Technical Product Specification

**Version:** MVP 1.0\
**Platform:** Android\
**Sales recording:** Individual sales and end-of-day stock counts\
**Storage:** Offline-first local database with cloud synchronisation\
**Initial market:** Zimbabwe\
**Primary users:** Small tuckshop owners and operators

------------------------------------------------------------------------

## 1. Product definition

### 1.1 Problem

Many small tuckshops manage their businesses using notebooks, memory and
calculators. This makes it difficult to:

-   Determine daily sales accurately.
-   Track customer debts and repayments.
-   Identify products that are running out.
-   Record business expenses.
-   Calculate profit.
-   Protect business records if a notebook or phone is lost.

Tuckshop Books digitises these activities without requiring owners to
understand accounting.

### 1.2 Product objectives

The application must:

1.  Record sales quickly.
2.  Track cash, mobile money and credit transactions.
3.  Maintain separate USD and ZiG records.
4.  Automatically update inventory.
5.  Track customer debts and repayments.
6.  Record business expenses.
7.  Calculate estimated gross and net profit.
8.  Support individual sales and end-of-day stock-count recording.
9.  Work without an internet connection.
10. Synchronise records with cloud storage when internet becomes
    available.

### 1.3 Design principles

  Principle            Implementation
  -------------------- ------------------------------------------------
  Simplicity           Large buttons and minimal forms
  Speed                Common sales recorded in under 10 seconds
  Offline-first        Local database is the primary working database
  Reliability          Transaction integrity and backups
  Financial accuracy   Separate currency ledgers
  Accountability       Transaction history and audit records
  Accessibility        Clear labels and readable text

------------------------------------------------------------------------

## 2. Technology architecture

### 2.1 Recommended stack

  -----------------------------------------------------------------------
  Component               Technology              Purpose
  ----------------------- ----------------------- -----------------------
  Mobile application      Flutter                 Android application and
                                                  interface

  Programming language    Dart                    Application logic

  Local database          SQLite                  Offline records

  Database package        Drift                   SQLite queries,
                                                  migrations and type
                                                  safety

  Cloud database          Supabase PostgreSQL     Central records

  Authentication          Supabase Auth           User accounts

  Cloud file storage      Supabase Storage        Backup files and
                                                  exports

  State management        Riverpod                Application state

  Navigation              GoRouter                Screen navigation

  Notifications           Flutter Local           Low-stock alerts
                          Notifications           

  WhatsApp                WhatsApp share links    Customer debt reminders

  Reports                 Flutter charting        Sales and profit
                          package                 summaries
  -----------------------------------------------------------------------

### 2.2 Architecture overview

``` text
Android application (Flutter)
          |
          v
Application business logic
          |
          v
Local SQLite database (Drift)
  |       |          |
  |       |          +-- Sync queue
  |       +------------- Sales, stock, debts, expenses
  +--------------------- Local reports
          |
          | Secure synchronisation over HTTPS
          v
Supabase
  |-- PostgreSQL database
  |-- Authentication
  |-- Cloud file storage
  +-- Row-level security
```

**Architecture rule:** SQLite is the primary working database. The
application must never require internet access to complete an ordinary
sale. Cloud synchronisation is an additional service, not a dependency
for operating the shop.

------------------------------------------------------------------------

## 3. Functional requirements

### 3.1 User registration and shop setup

The first time the application opens, the owner creates an account and
registers their tuckshop.

Required information:

-   Shop name.
-   Owner's name.
-   Phone number.
-   Password or supported secure authentication method.
-   Default display currency.
-   Shop opening date.

The application creates a unique shop ID.

The first version should support one shop per account. Multiple-shop
management can be added later.

#### Initial setup wizard

1.  Register or sign in.
2.  Enter shop details.
3.  Add opening stock.
4.  Set low-stock levels.
5.  Enter opening cash balances separately for USD and ZiG.
6.  Start using the application.

Product registration may be skipped and completed later.

### 3.2 Product management

Each product must contain:

  Field             Description
  ----------------- -------------------------------------
  Product ID        Unique identifier
  Product name      Product description
  Category          Drinks, groceries, toiletries, etc.
  Cost price        Buying price
  Selling price     Retail price
  Currency          USD or ZiG
  Quantity          Available stock
  Low-stock level   Warning threshold
  Unit              Piece, bottle, packet, kg, etc.
  Status            Active or inactive

Product operations:

-   Add and edit products.
-   Change buying and selling prices.
-   Update quantities.
-   Restock.
-   Record damaged or expired stock.
-   View stock movement history.
-   Archive discontinued products.

Business rules:

-   Changing a product price must never change previous sales.
-   Each sale stores historical product name, cost price, selling price
    and currency.
-   A product with zero stock displays an out-of-stock warning.
-   Stock overrides are allowed when necessary but must be recorded.

### 3.3 Sales management

The application supports two sales-recording methods.

#### A. Individual sale mode

The owner records every transaction as it happens.

Workflow:

1.  Select currency.
2.  Tap products.
3.  Adjust quantities if necessary.
4.  View basket total.
5.  Select payment method.
6.  Confirm sale.
7.  Save transaction.
8.  Deduct stock automatically.

Payment methods:

-   Cash.
-   Mobile money.
-   Credit.

Mobile money is recorded manually in the MVP. No payment gateway is
required.

**Mixed payments must be supported.** For example, a \$10 sale can be
paid with \$6 cash and \$4 mobile money.

For a partially paid credit sale, such as a \$10 sale with \$3 paid, the
remaining \$7 becomes customer debt. The customer must be selected or
registered before saving the credit portion.

#### B. End-of-day stock-count mode

This mode is for owners who are too busy to record every transaction.

The owner records stock quantities at the beginning and end of a trading
session.

Example:

  Product     Opening   Closing   Difference
  --------- --------- --------- ------------
  Bread            50        20           30
  Milk             40        15           25
  Sugar            25        10           15

If no other stock movements occurred, the differences represent
estimated quantities sold.

Formula:

`Estimated quantity sold = Opening quantity + Restocked quantity - Closing quantity - Wastage`

For bread:

`50 + 0 - 20 - 0 = 30 units sold`

If bread sells for \$1:

`Estimated sales = 30 × $1 = $30`

After calculating estimated sales, the owner must enter the payment
breakdown:

-   Cash received.
-   Mobile money received.
-   Credit issued.
-   Other adjustments, where applicable.

Stock counts cannot determine which customers bought on credit or
exactly how each customer paid. Credit must be allocated to actual
customers. Unallocated credit cannot be added to a customer's debt
automatically.

#### Preventing double-counting

Each trading session must use one recording mode:

-   Individual transaction mode; or
-   End-of-day stock-count mode.

The two modes cannot independently record the same products for the same
session. To change modes, the current session must be closed and
reconciled first.

### 3.4 Credit management

Customer registration fields:

-   Customer ID.
-   Customer name.
-   Phone number.
-   Registration date.
-   Optional notes.

Credit operations:

-   Record credit sale.
-   View outstanding balance.
-   Receive full or partial payment.
-   View payment history.
-   Send WhatsApp reminders.
-   View overdue debts.

Example customer ledger:

  Description                   USD
  --------------------- -----------
  Previous balance             5.00
  New credit sale              8.00
  Payment received            -3.00
  **Current balance**     **10.00**

USD and ZiG debts must have separate balances.

WhatsApp reminders are generated for the owner to review and send. The
app does not send messages automatically.

Example:

> Hello John, your outstanding tuckshop balance is US\$10. Please
> arrange payment when convenient. Thank you.

### 3.5 Stock management

The stock dashboard shows:

-   Total active products.
-   Products in stock.
-   Low-stock products.
-   Out-of-stock products.
-   Recent stock movements.

Every stock change must have a reason.

  Movement           Effect on stock
  ------------------ ----------------------
  Opening stock      Increase
  Restocking         Increase
  Sale               Decrease
  Damaged goods      Decrease
  Expired goods      Decrease
  Stock correction   Increase or decrease
  Customer return    Increase if saleable

Stock movements should be stored as records rather than only overwriting
the current quantity. This creates an audit trail.

### 3.6 Expense management

Expense categories:

-   Stock purchases.
-   Transport.
-   Rent.
-   Electricity.
-   Wages.
-   Repairs.
-   Other expenses.

Each expense includes:

-   Expense ID.
-   Category.
-   Description.
-   Amount.
-   Currency.
-   Date.
-   Payment method.
-   Optional receipt attachment.

**Accounting distinction:** Stock purchases increase inventory. They are
not immediately treated as operating expenses when calculating profit.
Cost of goods sold is recognised when products are sold. This prevents
the same stock cost from being counted twice.

### 3.7 Dashboard and reports

The daily dashboard displays:

  Indicator         Description
  ----------------- --------------------------------------
  Total sales       Value of recorded sales
  Cash received     Actual cash receipts
  Mobile money      Mobile money receipts
  Credit issued     New customer debt
  Debt repayments   Payments against old debt
  Expenses          Recorded expenses
  Gross profit      Revenue less cost of goods sold
  Net profit        Gross profit less operating expenses

USD and ZiG appear in separate sections.

MVP reports:

1.  Daily sales.
2.  Weekly sales.
3.  Monthly sales.
4.  Expenses.
5.  Outstanding debts.
6.  Stock.
7.  Profit.

Reports support date filtering and CSV export.

Profit formulas:

`Gross profit = Net sales - Cost of goods sold`

`Net profit = Gross profit - Operating expenses`

Net sales means sales revenue after discounts and returns. Debt
repayments are not new sales.

End-of-day stock-count sales should be marked as estimates, particularly
where payment and sales information is incomplete.

### 3.8 Cash management

The owner records opening balances for each currency and payment
account.

Example:

  Account              Opening balance
  ------------------ -----------------
  USD cash                        \$20
  USD mobile money                \$10
  ZiG cash                     ZiG 100
  ZiG mobile money              ZiG 50

Formula:

`Expected closing balance = Opening balance + Receipts - Payments`

At the end of the day, the owner enters actual counted balances. The
application displays the difference.

Cash and mobile money must be reconciled separately. Debt repayments are
receipts, not new sales.

------------------------------------------------------------------------

## 4. Screen flow and navigation

### 4.1 Main navigation

The five main navigation sections are:

1.  Home.
2.  Sell.
3.  Debts.
4.  Stock.
5.  Reports.

The **More** section contains:

-   Expenses.
-   Customers.
-   Cash management.
-   Transaction history.
-   Settings.
-   Backup and synchronisation.

### 4.2 Screen specifications

  Screen            Main components                         Primary action
  ----------------- --------------------------------------- ----------------
  Login             Phone/email, password                   Sign in
  Setup             Shop details, currency, opening stock   Create shop
  Home              Sales, cash, debts, alerts              Sell
  Sell              Product grid, basket                    Checkout
  Payment           Currency, methods, amounts              Confirm
  Stock count       Opening and closing quantities          Reconcile
  Debts             Customer list, balances                 Open ledger
  Customer ledger   Transactions, repayments                Record payment
  Stock             Products, quantities, alerts            Restock
  Expenses          Expense list and categories             Add expense
  Cash              Opening and closing balances            Reconcile
  Reports           Date filters, totals, charts            Export
  Settings          Shop, security, sync                    Save settings

### 4.3 Navigation flow

``` mermaid
flowchart TD
    A[Launch application] --> B{Authenticated?}
    B -->|No| C[Sign in or register]
    C --> D[Shop setup]
    B -->|Yes| E[Home dashboard]
    D --> E

    E --> F[Sell]
    E --> G[Debts]
    E --> H[Stock]
    E --> I[Reports]
    E --> J[More]

    F --> K{Recording mode}
    K -->|Individual| L[Product grid]
    L --> M[Basket]
    M --> N[Payment]
    N --> O[Save sale]
    K -->|Stock count| P[Opening and closing counts]
    P --> Q[Calculate estimated sales]
    Q --> R[Enter payment breakdown]
    R --> S[Reconcile session]

    G --> T[Customer list]
    T --> U[Customer ledger]
    U --> V[Record payment or reminder]

    H --> W[Product list]
    W --> X[Restock or adjust stock]

    J --> Y[Expenses, settings and backup]
```

------------------------------------------------------------------------

## 5. Database design

Use relational tables with UUID identifiers. UUIDs allow records created
on different devices to be synchronised without relying on local integer
IDs.

### 5.1 Entity relationship diagram

``` mermaid
erDiagram
    USERS ||--o{ SHOPS : owns
    SHOPS ||--o{ PRODUCTS : contains
    SHOPS ||--o{ CUSTOMERS : registers
    SHOPS ||--o{ SALES : records
    SHOPS ||--o{ EXPENSES : records
    SHOPS ||--o{ STOCK_SESSIONS : opens
    SHOPS ||--o{ CASH_SESSIONS : opens

    SALES ||--|{ SALE_ITEMS : contains
    PRODUCTS ||--o{ SALE_ITEMS : sold
    CUSTOMERS ||--o{ SALES : purchases
    SALES ||--o{ PAYMENTS : receives
    CUSTOMERS ||--o{ DEBT_PAYMENTS : makes

    PRODUCTS ||--o{ STOCK_MOVEMENTS : tracks
    STOCK_SESSIONS ||--o{ STOCK_COUNTS : contains
    PRODUCTS ||--o{ STOCK_COUNTS : counted

    SHOPS ||--o{ AUDIT_LOGS : maintains
    SHOPS ||--o{ SYNC_QUEUE : synchronises
```

### 5.2 Core tables

#### Table: users

  Column       Type        Description
  ------------ ----------- -------------------
  id           UUID        Primary key
  full_name    TEXT        User's name
  phone        TEXT        Phone number
  email        TEXT        Optional email
  created_at   TIMESTAMP   Registration date

Authentication credentials are managed by the authentication provider
and must not be stored as plain text.

#### Table: shops

  Column       Type        Description
  ------------ ----------- ------------------
  id           UUID        Primary key
  owner_id     UUID        User reference
  name         TEXT        Shop name
  phone        TEXT        Shop contact
  address      TEXT        Optional address
  timezone     TEXT        Africa/Harare
  created_at   TIMESTAMP   Creation date
  is_active    BOOLEAN     Shop status

#### Table: products

  Column            Type      Description
  ----------------- --------- ------------------------
  id                UUID      Primary key
  shop_id           UUID      Shop reference
  name              TEXT      Product name
  category          TEXT      Category
  unit              TEXT      Selling unit
  currency          TEXT      USD or ZiG
  cost_price        INTEGER   Cost in minor units
  selling_price     INTEGER   Price in minor units
  quantity          INTEGER   Current quantity/cache
  low_stock_level   INTEGER   Warning threshold
  is_active         BOOLEAN   Product status

#### Table: sales

  Column        Type        Description
  ------------- ----------- -----------------------------
  id            UUID        Primary key
  shop_id       UUID        Shop reference
  session_id    UUID        Trading session
  sale_number   TEXT        Human-readable number
  sale_mode     TEXT        Individual or stock count
  customer_id   UUID        Nullable
  currency      TEXT        USD or ZiG
  subtotal      INTEGER     Amount before discounts
  discount      INTEGER     Discount amount
  total         INTEGER     Final sale amount
  status        TEXT        Completed, voided, reversed
  created_at    TIMESTAMP   Transaction date

#### Table: sale_items

  Column          Type      Description
  --------------- --------- --------------------------
  id              UUID      Primary key
  sale_id         UUID      Sale reference
  product_id      UUID      Product reference
  product_name    TEXT      Historical name
  quantity        INTEGER   Quantity sold
  cost_price      INTEGER   Historical buying price
  selling_price   INTEGER   Historical selling price
  line_total      INTEGER   Total amount

#### Table: customers

  Column       Type        Description
  ------------ ----------- -------------------
  id           UUID        Primary key
  shop_id      UUID        Shop reference
  name         TEXT        Customer name
  phone        TEXT        Phone number
  created_at   TIMESTAMP   Registration date
  is_active    BOOLEAN     Customer status

#### Table: payments

Records money received against sales.

  Column           Type        Description
  ---------------- ----------- ----------------------
  id               UUID        Primary key
  sale_id          UUID        Sale reference
  amount           INTEGER     Amount received
  currency         TEXT        USD or ZiG
  payment_method   TEXT        Cash or mobile money
  created_at       TIMESTAMP   Payment date

A credit sale is represented by the unpaid portion of the sale, not by a
payment method that suggests money was received.

#### Table: debt_payments

  Column           Type        Description
  ---------------- ----------- ----------------------------
  id               UUID        Primary key
  customer_id      UUID        Customer reference
  sale_id          UUID        Optional invoice reference
  amount           INTEGER     Amount paid
  currency         TEXT        Currency
  payment_method   TEXT        Cash or mobile money
  created_at       TIMESTAMP   Payment date

#### Table: expenses

  Column           Type        Description
  ---------------- ----------- ------------------
  id               UUID        Primary key
  shop_id          UUID        Shop reference
  category         TEXT        Expense category
  description      TEXT        Description
  amount           INTEGER     Amount
  currency         TEXT        Currency
  payment_method   TEXT        Payment account
  created_at       TIMESTAMP   Date
  receipt_path     TEXT        Optional receipt

#### Table: stock_movements

  Column            Type        Description
  ----------------- ----------- ------------------------------------------
  id                UUID        Primary key
  product_id        UUID        Product reference
  movement_type     TEXT        Sale, restock, waste, adjustment, return
  quantity_change   INTEGER     Positive or negative
  reference_id      UUID        Related transaction
  reason            TEXT        Explanation
  created_at        TIMESTAMP   Movement date

#### Table: stock_sessions

  Column       Type        Description
  ------------ ----------- ---------------------
  id           UUID        Primary key
  shop_id      UUID        Shop reference
  mode         TEXT        Individual or count
  status       TEXT        Open or closed
  started_at   TIMESTAMP   Opening time
  closed_at    TIMESTAMP   Closing time

#### Table: stock_counts

  Column               Type      Description
  -------------------- --------- --------------------
  id                   UUID      Primary key
  session_id           UUID      Session reference
  product_id           UUID      Product reference
  opening_quantity     INTEGER   Opening stock
  restocked_quantity   INTEGER   Stock received
  wasted_quantity      INTEGER   Damaged or expired
  closing_quantity     INTEGER   Closing stock
  estimated_sold       INTEGER   Calculated sales

#### Table: cash_sessions

  Column             Type      Description
  ------------------ --------- ----------------------
  id                 UUID      Primary key
  shop_id            UUID      Shop reference
  currency           TEXT      USD or ZiG
  payment_account    TEXT      Cash or mobile money
  opening_balance    INTEGER   Opening amount
  expected_closing   INTEGER   Calculated amount
  actual_closing     INTEGER   Counted amount
  difference         INTEGER   Variance
  status             TEXT      Open or closed

#### Table: audit_logs

  Column        Type        Description
  ------------- ----------- ---------------------
  id            UUID        Primary key
  shop_id       UUID        Shop reference
  user_id       UUID        Actor
  action        TEXT        Action performed
  entity_type   TEXT        Sale, product, etc.
  entity_id     UUID        Affected record
  old_values    JSONB       Previous values
  new_values    JSONB       Updated values
  created_at    TIMESTAMP   Action time

#### Table: sync_queue

  Column        Type        Description
  ------------- ----------- -------------------------
  id            UUID        Primary key
  entity_type   TEXT        Table name
  entity_id     UUID        Record reference
  operation     TEXT        Insert, update, delete
  payload       JSON        Pending changes
  status        TEXT        Pending, synced, failed
  retry_count   INTEGER     Number of attempts
  created_at    TIMESTAMP   Queue date

The cloud database should also include a device registry, sync
checkpoints and record version information.

### 5.3 Database implementation rules

-   Store money as integer minor units, never floating-point values.
-   Define and test the minor-unit precision for each supported
    currency.
-   Store timestamps in UTC and display them in the shop's
    `Africa/Harare` timezone.
-   Use UUIDs for synchronised records.
-   Add `shop_id` to all shop-owned records.
-   Add indexes for shop ID, transaction date, product ID and customer
    ID.
-   Use database transactions for sale creation, payment creation and
    stock movement.
-   Preserve historical product and price snapshots.
-   Use migrations for schema changes.
-   Enforce foreign keys and valid currency and status values.
-   Derive balances from transaction records or maintain validated
    cached balances.

------------------------------------------------------------------------

## 6. Currency and financial rules

### 6.1 Separate currency ledgers

The application must never add USD and ZiG together automatically.

Example:

  Transaction             USD       ZiG
  ------------------- ------- ---------
  Sales                 \$100   ZiG 500
  Expenses               \$20   ZiG 100
  Outstanding debts      \$30   ZiG 200

These are separate balances.

An exchange-rate feature may be considered later, but it must never
alter historical records.

### 6.2 Debt calculation

`Outstanding debt = Credit sales - Debt repayments`

The application must support partial payments against individual
invoices and customer balances.

### 6.3 Stock calculation

`Closing stock = Opening stock + Stock received - Sales - Wastage + Saleable returns`

### 6.4 Profit calculation

`COGS = Sum(quantity sold × historical cost price)`

`Gross profit = Net sales - COGS`

`Net profit = Gross profit - Operating expenses`

Stock-count estimates must be labelled as estimates, not verified
individual sales.

### 6.5 Transaction corrections

Completed sales must never be permanently deleted.

Correction workflow:

1.  Owner opens transaction history.
2.  Selects the incorrect transaction.
3.  Selects Void or Reverse.
4.  Provides a reason.
5.  Application reverses the financial and stock effects.
6.  Original transaction remains visible.

Partial corrections use return or adjustment transactions.

------------------------------------------------------------------------

## 7. Offline functionality and cloud synchronisation

### 7.1 Offline operation

These functions must work without internet:

-   Product registration and editing.
-   Sales.
-   Stock deductions.
-   Credit sales.
-   Debt repayments.
-   Expenses.
-   Stock counts.
-   Daily reports.
-   Cash reconciliation.
-   Transaction corrections.

The application writes to SQLite first.

### 7.2 Synchronisation workflow

``` mermaid
flowchart TD
    A[User performs action] --> B[Save to SQLite]
    B --> C[Add change to sync queue]
    C --> D{Internet available?}
    D -->|No| E[Keep pending locally]
    E --> D
    D -->|Yes| F[Authenticate with cloud]
    F --> G[Upload pending records]
    G --> H{Upload successful?}
    H -->|No| I[Record error and retry later]
    I --> D
    H -->|Yes| J[Download cloud changes]
    J --> K[Resolve conflicts]
    K --> L[Update local database]
    L --> M[Mark records synchronised]
```

### 7.3 Conflict handling

The system must consider situations where the same shop is accessed from
two phones.

  Data                   Conflict policy
  ---------------------- --------------------------------------------
  Sales                  Append-only; never overwrite
  Debt payments          Append-only
  Expenses               Append-only; corrections through reversals
  Stock movements        Append-only
  Product descriptions   Versioned update
  Product prices         New price version
  Stock quantities       Recalculate from movements
  Customer details       Versioned update

Never use a simple last-write-wins rule for financial transactions.

For stock, calculate balances from opening quantities and stock
movements. If two offline devices make sales, retain both movements. If
stock becomes negative, flag it for reconciliation instead of discarding
a sale.

### 7.4 Sync indicators

Display simple statuses:

-   **Synced:** all records uploaded.
-   **Pending:** records waiting for internet.
-   **Failed:** synchronisation needs attention.

Allow the owner to trigger synchronisation manually.

### 7.5 Backup and restore

Provide two forms of protection.

**Cloud backup**

-   Automatic synchronisation.
-   Regular database backups.
-   Encrypted access.
-   Restore records on a new phone.

**Manual backup**

-   Export records.
-   Save to device storage.
-   Share through Android sharing options.
-   Restore from a previously generated backup.

Cloud synchronisation is not a complete backup strategy. Backups must be
retained independently, and restoration must be tested.

------------------------------------------------------------------------

## 8. Security and data protection

Required controls:

1.  Secure authentication.
2.  Optional application PIN.
3.  Secure local storage for sensitive information.
4.  Encrypted communication with cloud services.
5.  Row-level security in Supabase.
6.  Isolation of each shop's records by shop ID.
7.  No public access to customer records.
8.  Audit logs for financial corrections.
9.  Secure logout.
10. Backup restoration verification.

Supabase service-role credentials must never be included in the Android
application. The mobile application uses authenticated user credentials
and properly configured database access policies.

For the MVP, use one owner account per shop. Multiple staff accounts and
detailed permissions can be introduced later.

------------------------------------------------------------------------

## 9. Non-functional requirements

  -----------------------------------------------------------------------
  Requirement                         Target
  ----------------------------------- -----------------------------------
  Sale recording                      Under 10 seconds

  Application startup                 Under 3 seconds on supported
                                      devices

  Offline availability                All core functions

  Data persistence                    No lost completed transactions

  Synchronisation                     Automatic when connectivity returns

  Currency accuracy                   No cross-currency calculations

  Stock accuracy                      Reconciled against movement history

  Backup                              Manual and automatic cloud
                                      protection

  Android compatibility               Android 8.0+ target for MVP
                                      testing, subject to Flutter and
                                      plugin support

  Interface                           Responsive on smaller Android
                                      phones
  -----------------------------------------------------------------------

The application should be lightweight and avoid unnecessary background
services that consume battery or mobile data.

------------------------------------------------------------------------

## 10. Development roadmap

The recommended development period is eight weeks for a focused
developer or small team. Actual duration depends on experience, testing
and design requirements.

  -----------------------------------------------------------------------
  Stage                   Timeline                Deliverables
  ----------------------- ----------------------- -----------------------
  1\. Project foundation  Week 1                  Flutter project,
                                                  Android build,
                                                  SQLite/Drift, Supabase,
                                                  authentication,
                                                  migrations

  2\. Shop and products   Week 2                  Shop registration,
                                                  product management,
                                                  categories, currencies,
                                                  opening stock, stock
                                                  movements

  3\. Sales management    Week 3                  Product grid, basket,
                                                  payments, cash/mobile
                                                  money, credit sales,
                                                  transaction history

  4\. Customer debts      Week 4                  Customer registration,
                                                  ledgers, partial
                                                  repayments, balances,
                                                  WhatsApp reminders

  5\. Stock counts and    Week 5                  End-of-day counts,
  expenses                                        estimated sales,
                                                  payment breakdown,
                                                  expenses, stock alerts

  6\. Dashboard and       Week 6                  Daily dashboard, weekly
  reports                                         reports, profit
                                                  calculations, cash
                                                  reconciliation, CSV
                                                  export

  7\. Synchronisation and Week 7                  Offline sync queue,
  security                                        cloud sync, conflict
                                                  handling, security
                                                  policies, backup and
                                                  restore

  8\. Testing and         Week 8                  Functional, offline and
  deployment                                      financial testing,
                                                  device testing, pilot
                                                  deployment
  -----------------------------------------------------------------------

------------------------------------------------------------------------

## 11. Testing strategy

### 11.1 Functional testing

  Test                       Expected result
  -------------------------- --------------------------------------
  Record cash sale           Sale saved and stock reduced
  Record mobile money sale   Correct payment account updated
  Record credit sale         Customer debt increased
  Partial debt repayment     Balance reduced correctly
  Restock product            Stock increased
  Record damaged goods       Stock reduced
  Change selling price       Previous sale unchanged
  Void sale                  Financial and stock effects reversed
  Record ZiG sale            USD records unaffected
  End-of-day stock count     Estimated quantities calculated
  Mixed payment              Payment amounts add up to sale total

### 11.2 Offline testing

1.  Switch off mobile data.
2.  Switch off Wi-Fi.
3.  Record multiple transactions.
4.  Close and reopen the application.
5.  Restart the phone.
6.  Restore internet access.
7.  Verify all records synchronise.
8.  Repeat synchronisation to confirm records are not duplicated.

### 11.3 Pilot testing

Use five tuckshops for a 14-day trial.

  Indicator                             Success target
  ------------------------------ ---------------------
  Shops active in week 2           At least 3 out of 5
  Individual sale time                Under 10 seconds
  Sales recording accuracy                At least 95%
  Stock accuracy                          At least 90%
  Successful offline operation      100% of test cases
  Willingness to pay               At least 2 out of 5

Interview owners about what makes them stop recording sales, especially
during busy periods.

------------------------------------------------------------------------

## 12. MVP scope

  Feature                       MVP decision
  ----------------------------- --------------
  Individual sales              Include
  End-of-day stock counts       Include
  USD and ZiG                   Include
  Cash and mobile money         Include
  Credit book                   Include
  Partial debt payments         Include
  Stock management              Include
  Expenses                      Include
  Daily dashboard               Include
  Cash reconciliation           Include
  Cloud synchronisation         Include
  Backup and restore            Include
  WhatsApp reminders            Include
  Barcode scanning              Postpone
  Payment gateway integration   Postpone
  Multiple staff accounts       Postpone
  Online ordering               Postpone
  Supplier management           Postpone
  Advanced analytics            Postpone
  Multi-shop management         Postpone

------------------------------------------------------------------------

## 13. Final technical decisions

  Decision             Selected approach
  -------------------- ----------------------------
  Application          Tuckshop Books
  Platform             Android
  Framework            Flutter
  Language             Dart
  Local database       SQLite + Drift
  Cloud database       Supabase PostgreSQL
  Authentication       Supabase Auth
  Architecture         Offline-first
  Synchronisation      Background sync queue
  Sales recording      Individual + end-of-day
  Currency             Separate USD and ZiG
  Payment methods      Cash, mobile money, credit
  Backup               Cloud + manual export
  Initial deployment   Five tuckshops

------------------------------------------------------------------------

## 14. Definition of a completed MVP

The MVP is ready for pilot deployment when:

-   [ ] An owner can register a shop.
-   [ ] Products can be added and prices changed.
-   [ ] Individual sales work offline.
-   [ ] End-of-day stock counting works.
-   [ ] Sales cannot accidentally be counted twice.
-   [ ] Stock updates automatically.
-   [ ] Customer debts and partial repayments work.
-   [ ] USD and ZiG remain separate.
-   [ ] Expenses are recorded.
-   [ ] Daily sales and profit summaries are correct.
-   [ ] Cash reconciliation works.
-   [ ] Transactions can be reversed.
-   [ ] Data synchronises when internet returns.
-   [ ] Records can be restored on another phone.
-   [ ] Financial records remain intact after application restarts.

------------------------------------------------------------------------

## 15. Recommended implementation order

Do not build all screens at once. Build the database, financial
calculations and sale-recording engine first.

Recommended implementation sequence:

1.  Create the Flutter project and Android build.
2.  Configure SQLite and Drift migrations.
3.  Configure Supabase authentication and database security.
4.  Build shop registration and product management.
5.  Implement the individual sales engine.
6.  Implement stock movements and transaction reversals.
7.  Add customer debts and repayments.
8.  Add end-of-day stock-count mode.
9.  Add expenses, cash reconciliation and reports.
10. Implement cloud synchronisation and backup restoration.
11. Complete testing and deploy to the five-shop pilot.

### Proposed project structure

``` text
tuckshop_books/
├── lib/
│   ├── main.dart
│   ├── app/
│   │   ├── router.dart
│   │   └── theme.dart
│   ├── core/
│   │   ├── database/
│   │   ├── sync/
│   │   └── security/
│   ├── features/
│   │   ├── authentication/
│   │   ├── dashboard/
│   │   ├── products/
│   │   ├── sales/
│   │   ├── stock/
│   │   ├── customers/
│   │   ├── debts/
│   │   ├── expenses/
│   │   ├── reports/
│   │   └── cash/
│   └── shared/
├── test/
├── android/
└── pubspec.yaml
```

**Final recommendation:** Build the database, financial calculations and
sale-recording engine before polishing the interface. A beautiful
interface cannot compensate for incorrect stock or debt calculations.
