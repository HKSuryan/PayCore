-- At most one payment per order may be in progress or successful, so two simultaneous "pay" requests can never
-- charge the customer twice. Failed payments are left out of the index, so the customer can try again.
CREATE UNIQUE INDEX payments_one_active_per_order ON payments (order_id) WHERE status <> 'FAILED';
