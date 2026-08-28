CREATE TABLE subscriptions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    type VARCHAR(16) NOT NULL,
    activation_date DATE NOT NULL,
    deactivation_date DATE,
    is_active BOOLEAN NOT NULL
);

CREATE UNIQUE INDEX idx_unique_active_user
    ON subscriptions (user_id)
    WHERE is_active = true;

CREATE TABLE invoices (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    subscription_id UUID NOT NULL REFERENCES subscriptions(id),
    subscription_type VARCHAR(16) NOT NULL,
    billing_date DATE NOT NULL,
    activation_date DATE NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX idx_invoice_subscription_date
    ON invoices (subscription_id, billing_date);

CREATE TABLE outbox_messages (
    id UUID PRIMARY KEY,
    exchange VARCHAR(255) NOT NULL,
    routing_key VARCHAR(255) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    processed_at TIMESTAMP,
    error_message TEXT,
    retry_count INTEGER NOT NULL
);