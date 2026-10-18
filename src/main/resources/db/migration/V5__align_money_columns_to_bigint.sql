-- Align VND money columns with JPA Long mappings (BIGINT).
-- Hibernate validate expects bigint; V1 created these as numeric.

ALTER TABLE product
    ALTER COLUMN price TYPE BIGINT USING price::bigint,
    ALTER COLUMN original_price TYPE BIGINT USING original_price::bigint,
    ALTER COLUMN cost_of_goods TYPE BIGINT USING cost_of_goods::bigint;

ALTER TABLE product_listing
    ALTER COLUMN channel_price TYPE BIGINT USING channel_price::bigint;

ALTER TABLE cost_profile
    ALTER COLUMN shipping_cost TYPE BIGINT USING shipping_cost::bigint,
    ALTER COLUMN ad_cost_per_order TYPE BIGINT USING ad_cost_per_order::bigint,
    ALTER COLUMN net_profit TYPE BIGINT USING net_profit::bigint,
    ALTER COLUMN breakeven_price TYPE BIGINT USING breakeven_price::bigint;

ALTER TABLE order_header
    ALTER COLUMN total_amount TYPE BIGINT USING total_amount::bigint;

ALTER TABLE order_line
    ALTER COLUMN unit_price TYPE BIGINT USING unit_price::bigint;

ALTER TABLE ad_campaign
    ALTER COLUMN daily_budget TYPE BIGINT USING daily_budget::bigint,
    ALTER COLUMN total_revenue TYPE BIGINT USING total_revenue::bigint;

ALTER TABLE promotion
    ALTER COLUMN max_discount TYPE BIGINT USING max_discount::bigint,
    ALTER COLUMN min_order_value TYPE BIGINT USING min_order_value::bigint;

ALTER TABLE promotion_product
    ALTER COLUMN profit_before TYPE BIGINT USING profit_before::bigint,
    ALTER COLUMN profit_after TYPE BIGINT USING profit_after::bigint;
