# Risk boundary

Risk policy is deterministic and versioned. It is evaluated independently of AI. The default policy disables trading.

The gate rejects invalid equity, invalid proposed loss, invalid exposure inputs, per-trade limit breaches, portfolio limit breaches and daily-loss limit breaches. AI has no API for placing orders, changing risk policy or mutating accounting.

Live execution is out of scope for the foundation and requires a separate security and product review.
