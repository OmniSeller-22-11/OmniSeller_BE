ALTER TABLE shop
    ADD COLUMN shop_type VARCHAR(8) NOT NULL DEFAULT 'normal' CHECK (shop_type IN ('normal','mall')),
    ADD COLUMN business_entity VARCHAR(12) NOT NULL DEFAULT 'household' CHECK (business_entity IN ('household','enterprise'));

CREATE TABLE fee_schedule (
    id              BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    channel         VARCHAR(15)  NOT NULL CHECK (channel IN ('shopee','tiktok_shop','website')),
    fee_type        VARCHAR(12)  NOT NULL CHECK (fee_type IN ('commission','payment','service','tax_vat','tax_pit')),
    category_code   VARCHAR(100),
    shop_type       VARCHAR(8)   CHECK (shop_type IN ('normal','mall')),
    rate_pct        NUMERIC(6,3) NOT NULL DEFAULT 0 CHECK (rate_pct >= 0 AND rate_pct < 100),
    fixed_amount    BIGINT       NOT NULL DEFAULT 0 CHECK (fixed_amount >= 0),
    cap_amount      BIGINT       CHECK (cap_amount >= 0),
    fee_base        VARCHAR(24)  NOT NULL DEFAULT 'price' CHECK (fee_base IN ('price','price_after_shop_voucher')),
    effective_from  DATE         NOT NULL,
    effective_to    DATE,
    source_url      TEXT,
    note            VARCHAR(255),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX idx_fee_schedule_lookup ON fee_schedule (channel, fee_type, effective_from DESC);

INSERT INTO fee_schedule (channel, fee_type, rate_pct, effective_from, source_url, note) VALUES
('shopee',      'tax_vat', 1.000, '2025-07-01', 'https://www.vcci.com.vn/en/news/san-giao-dich-thuong-mai-dien-tu-nop-thue-thay-cho-ho-kinh-doanh-tu-ngay-1-7', 'Nghi dinh 117/2025/ND-CP: san khau tru VAT cua ho kinh doanh'),
('shopee',      'tax_pit', 0.500, '2025-07-01', 'https://www.vcci.com.vn/en/news/san-giao-dich-thuong-mai-dien-tu-nop-thue-thay-cho-ho-kinh-doanh-tu-ngay-1-7', 'Nghi dinh 117/2025/ND-CP: san khau tru thue TNCN cua ho kinh doanh'),
('tiktok_shop', 'tax_vat', 1.000, '2025-07-01', 'https://www.vcci.com.vn/en/news/san-giao-dich-thuong-mai-dien-tu-nop-thue-thay-cho-ho-kinh-doanh-tu-ngay-1-7', 'Nghi dinh 117/2025/ND-CP: san khau tru VAT cua ho kinh doanh'),
('tiktok_shop', 'tax_pit', 0.500, '2025-07-01', 'https://www.vcci.com.vn/en/news/san-giao-dich-thuong-mai-dien-tu-nop-thue-thay-cho-ho-kinh-doanh-tu-ngay-1-7', 'Nghi dinh 117/2025/ND-CP: san khau tru thue TNCN cua ho kinh doanh');
