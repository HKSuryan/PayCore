# ADR-001: Store and compute amounts as whole paise in a 64-bit integer

- **Status:** Accepted
- **Date:** 2026-12-19

## Context

PayCore moves money between customers, merchants and its own fee account. Every amount must be exact: the ledger
must balance to the last paisa, and a reconciliation job will check that it does. An amount that is off by a
fraction of a paisa is a bug, even when nobody notices it at first.

INR has 100 paise to the rupee, so the smallest amount we ever handle is one paisa.

## Decision

Every amount is a whole number of paise:

- **In the database:** `BIGINT` columns, for example `orders.amount`. `CHECK (amount > 0)` rejects zero and negative
  amounts.
- **In Java:** `long` inside the `Money` record, which also carries the currency. Arithmetic goes through
  `Math.addExact` and `Math.subtractExact`, which throw on overflow instead of wrapping around.
- **In the API:** integers named for their unit, such as `"amountPaise": 49900` for ₹499.00. The API rejects `10.5`
  and `"100"` instead of rounding or converting them.

Amounts are converted to rupees only for display, at the very edge of the system.

## Alternatives considered

### `double` or `float` rupees

Rejected. Binary floating point cannot represent most decimal fractions exactly: in Java, `0.1 + 0.2` is
`0.30000000000000004`. Each error is tiny, but errors add up across thousands of ledger entries, and comparing two
amounts for equality becomes unreliable.

### `BigDecimal` rupees with `NUMERIC` columns

A reasonable choice that is exact, and common in banking systems. We rejected it because, for one currency with a
fixed number of decimal places, it adds cost without adding correctness:

- Every operation needs a scale and a rounding mode, and forgetting one throws at runtime or rounds the wrong way.
- `equals` compares scale as well as value, so `new BigDecimal("2.0")` does not equal `new BigDecimal("2.00")`.
- `NUMERIC` is slower to compute and index in Postgres than `BIGINT`, which matters for balance queries that sum
  many ledger rows.

### Rupees as decimal strings in the API

Rejected. Every client would have to parse them correctly, and different languages parse decimals differently.
Several large payment APIs use integer minor units for the same reason.

## Consequences

- **Exactness:** addition and subtraction of paise are always exact, and the ledger can balance to zero exactly.
- **Range:** a `long` holds up to 9,223,372,036,854,775,807 paise, about ₹92 quadrillion. That is far beyond any
  real amount, and overflow still throws instead of silently corrupting a balance.
- **Division must be explicit:** fees are a percentage, so they can produce fractions of a paisa. The rule will be
  `fee = amount × feeBps ÷ 10,000`, rounded down, with the merchant receiving `amount − fee`. The two parts then
  always add up to the original amount. The multiplication must use `Math.multiplyExact`, because `amount × feeBps`
  overflows long before the amount itself does.
- **Units are part of names:** a field called `amount` does not say whether it is rupees or paise, so names carry
  the unit, as in `amountPaise`.
- **Other currencies:** not every currency has two decimal places. JPY has none and KWD has three. Supporting more
  currencies would mean storing each amount in its own currency's smallest unit, which `Money` makes possible
  because it already carries the currency.
