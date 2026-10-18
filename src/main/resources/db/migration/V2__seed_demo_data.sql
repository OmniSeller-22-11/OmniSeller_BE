-- =============================================================
-- OmniSeller Demo Seed Data
-- =============================================================

-- 1. Workspace
INSERT INTO workspace (id, name, created_at) VALUES
('10000000-0000-0000-0000-000000000001', '22.11 Creatives', now());

-- 2. Users (password: OmniPass2026! — hashed via pgcrypto BCrypt)
INSERT INTO user_account (id, email, name, avatar_initials, password_hash) VALUES
('a0000000-0000-0000-0000-000000000001', 'hoanglan.omni@gmail.com', 'Hoàng Lân', 'HL',
    crypt('OmniPass2026!', gen_salt('bf', 10))),
('a0000000-0000-0000-0000-000000000002', 'minhanh.omni@gmail.com', 'Trần Minh Anh', 'TM',
    crypt('OmniPass2026!', gen_salt('bf', 10))),
('a0000000-0000-0000-0000-000000000003', 'thuha.seller@gmail.com', 'Lê Thu Hà', 'LT',
    crypt('OmniPass2026!', gen_salt('bf', 10)));

-- 3. Memberships
INSERT INTO membership (id, workspace_id, user_id, role, status, created_at) VALUES
('b0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001',
    'a0000000-0000-0000-0000-000000000001', 'owner', 'active', now()),
('b0000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001',
    'a0000000-0000-0000-0000-000000000002', 'manager', 'active', now()),
('b0000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001',
    'a0000000-0000-0000-0000-000000000003', 'staff', 'invited', now());

-- 4. Permissions — Owner (full access)
INSERT INTO permission (membership_id, module, can_view, can_edit) VALUES
('b0000000-0000-0000-0000-000000000001', 'product',  true, true),
('b0000000-0000-0000-0000-000000000001', 'shop',     true, true),
('b0000000-0000-0000-0000-000000000001', 'task_ai',  true, true),
('b0000000-0000-0000-0000-000000000001', 'settings', true, true);

-- Permissions — Manager (all view+edit except settings edit)
INSERT INTO permission (membership_id, module, can_view, can_edit) VALUES
('b0000000-0000-0000-0000-000000000002', 'product',  true, true),
('b0000000-0000-0000-0000-000000000002', 'shop',     true, true),
('b0000000-0000-0000-0000-000000000002', 'task_ai',  true, true),
('b0000000-0000-0000-0000-000000000002', 'settings', true, false);

-- Permissions — Staff (view only, no settings)
INSERT INTO permission (membership_id, module, can_view, can_edit) VALUES
('b0000000-0000-0000-0000-000000000003', 'product',  true, false),
('b0000000-0000-0000-0000-000000000003', 'shop',     true, false),
('b0000000-0000-0000-0000-000000000003', 'task_ai',  true, false),
('b0000000-0000-0000-0000-000000000003', 'settings', false, false);

-- 5. Subscription — Premium plan (plan_id=2), expires 12/11/2026
INSERT INTO subscription (id, workspace_id, plan_id, billing_cycle,
    current_period_start, current_period_end, status, ai_used_count, ai_quota_reset_date)
VALUES
('c0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001',
    2, 'monthly', '2026-10-12', '2026-11-12', 'active', 42, '2026-11-12');

-- 6. Shops
INSERT INTO shop (id, workspace_id, channel, shop_name, external_shop_id,
    connection_status, last_synced_at, product_count) VALUES
('d0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001',
    'shopee', 'Shopee • 22.11 Official', 'SHP-OFFICIAL-01', 'connected',
    now() - interval '5 minutes', 206),
('d0000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001',
    'shopee', 'Shopee • 22.11 Outlet', 'SHP-OUTLET-02', 'needs_reconnect',
    now() - interval '6 hours', 112),
('d0000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001',
    'tiktok_shop', 'TikTok Shop • 22.11', 'TTS-VN-88', 'connected',
    now() - interval '15 minutes', 128),
('d0000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001',
    'website', 'Website • 2211.vn', 'WEB-2211-MAIN', 'sync_error',
    now() - interval '2 hours', 86);

-- 7. Products
INSERT INTO product (id, workspace_id, sku, name, price, stock, stock_status, status) VALUES
('e0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001',
    'MX-MINI-01', 'Máy xay mini', 420000, 45, 'safe', 'active'),
('e0000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001',
    'BGN-900-BLU', 'Bình giữ nhiệt 900ml', 185000, 12, 'low', 'active'),
('e0000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001',
    'NCKD-50', 'Nồi chiên không dầu 5L', 1250000, 28, 'safe', 'active');

-- 8. Product Listings (on Shopee Official)
INSERT INTO product_listing (product_id, shop_id, external_item_id, channel_price, channel_stock,
    channel_status, is_synced, last_synced_at) VALUES
('e0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000001',
    'SHOPEE-MX-001', 420000, 45, 'normal', true, now() - interval '5 minutes'),
('e0000000-0000-0000-0000-000000000002', 'd0000000-0000-0000-0000-000000000001',
    'SHOPEE-BGN-002', 185000, 12, 'normal', true, now() - interval '5 minutes'),
('e0000000-0000-0000-0000-000000000003', 'd0000000-0000-0000-0000-000000000001',
    'SHOPEE-NCKD-003', 1250000, 28, 'normal', true, now() - interval '5 minutes');

-- 9. Audit Log entries
INSERT INTO audit_log (workspace_id, membership_id, action_type, shop_id, description, before_value, after_value, created_at) VALUES
('10000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000002',
    'price', 'd0000000-0000-0000-0000-000000000001',
    'Đổi giá Máy xay mini từ 450.000₫ thành 420.000₫',
    '{"price": 450000}', '{"price": 420000}',
    '2026-10-13 14:32:00+07'),
('10000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001',
    'permission', null,
    'Cập nhật quyền của Lê Thu Hà',
    '{"shop": "view"}', '{"shop": "view_edit"}',
    '2026-10-13 10:15:00+07'),
('10000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000003',
    'product', 'd0000000-0000-0000-0000-000000000001',
    'Cập nhật tồn kho Bình giữ nhiệt 900ml',
    '{"stock": 12}', '{"stock": 45}',
    '2026-10-12 09:40:00+07'),
('10000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001',
    'plan', null,
    'Gia hạn gói Premium (đến 12/11/2026)',
    '{"period_end": "2026-10-12"}', '{"period_end": "2026-11-12"}',
    '2026-10-12 16:20:00+07'),
('10000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001',
    'login', null,
    'Đăng nhập từ Chrome / Windows',
    null, null,
    '2026-10-14 08:00:00+07');

-- 10. AI Reminders
INSERT INTO ai_reminder (workspace_id, reminder_type, severity, target_product_id,
    title, subtitle, action_label, status, created_at) VALUES
('10000000-0000-0000-0000-000000000001', 'stock_low', 'warning',
    'e0000000-0000-0000-0000-000000000002',
    'Bình giữ nhiệt 900ml sắp hết hàng',
    'Tồn kho còn 12 sản phẩm, dự kiến hết trong 3 ngày',
    'Kiểm tra kho', 'open', now() - interval '2 hours'),
('10000000-0000-0000-0000-000000000001', 'missing_keywords', 'info',
    'e0000000-0000-0000-0000-000000000001',
    'Máy xay mini thiếu từ khóa SEO',
    'Thiếu 3 từ khóa quan trọng: "máy xay sinh tố", "máy xay cầm tay", "blender mini"',
    'Tối ưu', 'open', now() - interval '1 day'),
('10000000-0000-0000-0000-000000000001', 'ads_below_breakeven', 'critical',
    'e0000000-0000-0000-0000-000000000003',
    'Quảng cáo Nồi chiên không dầu 5L dưới điểm hòa vốn',
    'ROAS thực tế 1.8x, cần tối thiểu 2.5x để hòa vốn',
    'Xử lý', 'open', now() - interval '30 minutes');
