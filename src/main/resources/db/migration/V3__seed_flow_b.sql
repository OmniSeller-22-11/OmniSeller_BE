-- =============================================================
-- OmniSeller Flow B Seed Data
-- UUIDs must be hex-only and match V2 seed IDs:
--   workspace  10000000-...
--   membership b0000000-...
--   shop       d0000000-...
--   product    e0000000-...
-- =============================================================

-- Update products with cost_of_goods and more details
UPDATE product SET cost_of_goods = 180000, original_price = 499000,
    category_path = 'Gia dụng > Máy xay', brand = '22.11 Home',
    description = 'Máy xay mini đa năng, công suất 300W, cối thủy tinh 600ml. Phù hợp xay sinh tố, xay thực phẩm.'
WHERE id = 'e0000000-0000-0000-0000-000000000001';

UPDATE product SET cost_of_goods = 65000, original_price = 250000,
    category_path = 'Gia dụng > Bình nước', brand = '22.11 Home',
    description = 'Bình giữ nhiệt inox 304, giữ nhiệt 24h, dung tích 900ml. Nắp kín, chống rò rỉ.'
WHERE id = 'e0000000-0000-0000-0000-000000000002';

UPDATE product SET cost_of_goods = 520000, original_price = 1590000,
    category_path = 'Gia dụng > Nồi chiên', brand = '22.11 Home',
    description = 'Nồi chiên không dầu 5L, 8 chế độ nấu, màn hình cảm ứng LED. Tiết kiệm dầu mỡ, tốt cho sức khỏe.'
WHERE id = 'e0000000-0000-0000-0000-000000000003';

-- Cost Profiles
INSERT INTO cost_profile (id, product_id, shop_id, platform_fee_pct, shipping_cost, ad_cost_per_order, net_profit, net_margin_pct, breakeven_price) VALUES
('f0000000-0000-0000-0000-000000000001',
    'e0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000001',
    9.50, 25000, 18000, 157100, 37.40, 262900),
('f0000000-0000-0000-0000-000000000002',
    'e0000000-0000-0000-0000-000000000002', 'd0000000-0000-0000-0000-000000000001',
    9.50, 15000, 8000, 79425, 42.93, 105575),
('f0000000-0000-0000-0000-000000000003',
    'e0000000-0000-0000-0000-000000000003', 'd0000000-0000-0000-0000-000000000001',
    9.50, 35000, 45000, 531250, 42.50, 718750),
('f0000000-0000-0000-0000-000000000004',
    'e0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000003',
    5.00, 20000, 22000, 159000, 37.86, 261000);

-- Ad Campaigns
INSERT INTO ad_campaign (id, workspace_id, product_id, shop_id, name, channel_ad_type, objective, daily_budget, start_date, end_date, total_revenue, roas_actual, roas_breakeven, health_status) VALUES
('ac000000-0000-0000-0000-000000000001',
    '10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001',
    'd0000000-0000-0000-0000-000000000001',
    'Shopee Ads - Máy xay mini Flash Sale', 'shopee_ads', 'conversions',
    150000, '2026-10-10', '2026-10-31', 4200000, 6.84, 4.10, 'good'),
('ac000000-0000-0000-0000-000000000002',
    '10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000003',
    'd0000000-0000-0000-0000-000000000001',
    'Shopee Ads - Nồi chiên KD awareness', 'shopee_ads', 'awareness',
    200000, '2026-10-08', '2026-10-28', 1080000, 1.80, 2.50, 'below_breakeven'),
('ac000000-0000-0000-0000-000000000003',
    '10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001',
    'd0000000-0000-0000-0000-000000000003',
    'TikTok Ads - Máy xay mini viral', 'tiktok_ads', 'traffic',
    100000, '2026-10-12', '2026-11-12', 820000, 3.20, 4.10, 'below_breakeven');

-- Promotions
INSERT INTO promotion (id, workspace_id, promo_type, discount_mode, discount_value, max_discount, min_order_value, starts_at, ends_at, applied_shop_ids, status) VALUES
('a1000000-0000-0000-0000-000000000001',
    '10000000-0000-0000-0000-000000000001', 'voucher', 'percent', 15.00, 100000, 300000,
    '2026-10-15 00:00:00+07', '2026-10-25 23:59:59+07',
    '["d0000000-0000-0000-0000-000000000001","d0000000-0000-0000-0000-000000000003"]', 'active'),
('a1000000-0000-0000-0000-000000000002',
    '10000000-0000-0000-0000-000000000001', 'flash_sale', 'fixed', 50000.00, null, null,
    '2026-10-20 12:00:00+07', '2026-10-20 14:00:00+07',
    '["d0000000-0000-0000-0000-000000000001"]', 'draft'),
('a1000000-0000-0000-0000-000000000003',
    '10000000-0000-0000-0000-000000000001', 'combo', 'percent', 10.00, 200000, 500000,
    '2026-10-18 00:00:00+07', '2026-11-01 23:59:59+07',
    '["d0000000-0000-0000-0000-000000000001","d0000000-0000-0000-0000-000000000003"]', 'active');

-- Rule Packs
INSERT INTO rule_pack (channel, version_date, rules) VALUES
('shopee', '2026-10-01', '{
    "banned_words": ["giá rẻ nhất", "cam kết", "number 1", "#1"],
    "title_min_length": 25,
    "title_max_length": 120,
    "required_seo_keywords": 3,
    "image_min_count": 3,
    "description_min_length": 100
}'),
('tiktok_shop', '2026-10-01', '{
    "banned_words": ["giá rẻ nhất", "cam kết", "best seller", "trending #1"],
    "title_min_length": 20,
    "title_max_length": 100,
    "required_seo_keywords": 2,
    "image_min_count": 5,
    "description_min_length": 80
}');

-- Content Checks
INSERT INTO content_check (id, product_listing_id, rule_pack_id, score, max_score,
    banned_words_result, banned_words_detail, title_length_result,
    seo_keywords_result, seo_keywords_detail, listing_rules_result, formatting_result) VALUES
('cc000000-0000-0000-0000-000000000001',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000001' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    1, 4, 5, 'pass', '{}', 'pass', 'warning', '{"missing": ["máy xay sinh tố", "blender mini"]}', 'pass', 'pass'),
('cc000000-0000-0000-0000-000000000002',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000002' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    1, 3, 5, 'pass', '{}', 'fail', 'warning', '{"missing": ["bình inox 304", "giữ nhiệt 24h"]}', 'pass', 'fail'),
('cc000000-0000-0000-0000-000000000003',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000003' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    1, 5, 5, 'pass', '{}', 'pass', 'pass', '{}', 'pass', 'pass');

-- Orders (in the 2026-10 partition)
INSERT INTO order_header (id, shop_id, external_order_id, status, item_count, total_amount, ordered_at, synced_at) VALUES
('a2000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000001',
    'SHP-ORD-20261014-001', 'completed', 2, 605000,
    '2026-10-14 09:15:00+07', '2026-10-14 09:20:00+07'),
('a2000000-0000-0000-0000-000000000002', 'd0000000-0000-0000-0000-000000000001',
    'SHP-ORD-20261014-002', 'shipping', 1, 1250000,
    '2026-10-14 10:30:00+07', '2026-10-14 10:35:00+07'),
('a2000000-0000-0000-0000-000000000003', 'd0000000-0000-0000-0000-000000000003',
    'TTS-ORD-20261013-001', 'completed', 3, 1445000,
    '2026-10-13 14:00:00+07', '2026-10-13 14:10:00+07'),
('a2000000-0000-0000-0000-000000000004', 'd0000000-0000-0000-0000-000000000001',
    'SHP-ORD-20261013-003', 'completed', 1, 420000,
    '2026-10-13 16:45:00+07', '2026-10-13 16:50:00+07'),
('a2000000-0000-0000-0000-000000000005', 'd0000000-0000-0000-0000-000000000003',
    'TTS-ORD-20261012-001', 'completed', 2, 840000,
    '2026-10-12 11:00:00+07', '2026-10-12 11:05:00+07'),
('a2000000-0000-0000-0000-000000000006', 'd0000000-0000-0000-0000-000000000001',
    'SHP-ORD-20261012-002', 'cancelled', 1, 185000,
    '2026-10-12 08:30:00+07', '2026-10-12 08:35:00+07');

-- Order Lines
INSERT INTO order_line (order_id, product_listing_id, product_name, quantity, unit_price) VALUES
('a2000000-0000-0000-0000-000000000001',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000001' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    'Máy xay mini', 1, 420000),
('a2000000-0000-0000-0000-000000000001',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000002' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    'Bình giữ nhiệt 900ml', 1, 185000),
('a2000000-0000-0000-0000-000000000002',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000003' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    'Nồi chiên không dầu 5L', 1, 1250000),
('a2000000-0000-0000-0000-000000000003', null, 'Máy xay mini', 2, 420000),
('a2000000-0000-0000-0000-000000000003', null, 'Bình giữ nhiệt 900ml', 1, 185000),
('a2000000-0000-0000-0000-000000000003', null, 'Nồi chiên không dầu 5L', 1, 840000),
('a2000000-0000-0000-0000-000000000004',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000001' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    'Máy xay mini', 1, 420000),
('a2000000-0000-0000-0000-000000000005', null, 'Máy xay mini', 2, 420000),
('a2000000-0000-0000-0000-000000000006',
    (SELECT id FROM product_listing WHERE product_id = 'e0000000-0000-0000-0000-000000000002' AND shop_id = 'd0000000-0000-0000-0000-000000000001'),
    'Bình giữ nhiệt 900ml', 1, 185000);
