-- =============================================================
-- OmniSeller Flow C Seed Data — AI Interactions & Reminders
-- UUIDs must be hex-only and match V2 seed IDs
-- =============================================================

-- AI Interactions (4 sample records)
INSERT INTO ai_interaction (id, membership_id, product_id, shop_id, context_label,
    selected_text, user_question, verdict, risk_level, ai_reason, ai_suggestion,
    user_action, created_at) VALUES
('a3000000-0000-0000-0000-000000000001',
    'b0000000-0000-0000-0000-000000000001',
    'e0000000-0000-0000-0000-000000000002',
    'd0000000-0000-0000-0000-000000000001',
    'Bình giữ nhiệt • Shopee',
    'Bình giữ nhiệt inox 304, giữ nhiệt 24h, dung tích 900ml. Nắp kín, chống rò rỉ.',
    'Đoạn này đã đúng quy định sàn chưa?',
    'needs_improvement', 'medium',
    'Mô tả chưa có từ khoá SEO quan trọng. Nên bổ sung thêm từ khoá liên quan đến công dụng và chất liệu.',
    'Bình giữ nhiệt inox 304 cao cấp, giữ nóng lạnh 24h, dung tích 900ml. Nắp kín chống rò rỉ, an toàn thực phẩm.',
    NULL, now() - interval '2 hours'),

('a3000000-0000-0000-0000-000000000002',
    'b0000000-0000-0000-0000-000000000001',
    'e0000000-0000-0000-0000-000000000002',
    'd0000000-0000-0000-0000-000000000001',
    'Bình giữ nhiệt • Shopee',
    '185.000₫',
    'Có nên giảm giá còn 175.000₫ không?',
    'ok', 'low',
    'Giá 175.000₫ vẫn đảm bảo biên lợi nhuận trên 40% so với giá vốn 65.000₫. Có thể giảm để tăng sức cạnh tranh.',
    NULL,
    'applied', now() - interval '1 day 3 hours'),

('a3000000-0000-0000-0000-000000000003',
    'b0000000-0000-0000-0000-000000000001',
    'e0000000-0000-0000-0000-000000000001',
    'd0000000-0000-0000-0000-000000000003',
    'Máy xay mini • TikTok',
    'Máy xay mini đa năng cam kết hiệu quả tốt nhất thị trường',
    'Kiểm tra từ khóa cấm trong tiêu đề',
    'risky', 'high',
    'Phát hiện 2 từ ngữ vi phạm: "cam kết hiệu quả" và "tốt nhất thị trường". TikTok Shop có thể từ chối duyệt hoặc hạn chế hiển thị.',
    'Máy xay mini đa năng công suất 300W, cối thủy tinh 600ml, xay nhuyễn trong 30 giây',
    'copied', now() - interval '1 day 5 hours'),

('a3000000-0000-0000-0000-000000000004',
    'b0000000-0000-0000-0000-000000000001',
    'e0000000-0000-0000-0000-000000000003',
    'd0000000-0000-0000-0000-000000000001',
    'Nồi chiên • Shopee',
    'Nồi chiên không dầu 5L, 8 chế độ nấu, màn hình cảm ứng LED.',
    'Viết lại mô tả theo phong cách Gen Z',
    'ok', 'low',
    'Nội dung hiện tại đã chuẩn. Có thể thêm phong cách trẻ trung hơn để thu hút nhóm khách hàng Gen Z.',
    NULL,
    'dismissed', now() - interval '2 days');

-- AI Reminders (3 sample records) — enums must match V1 CHECK (lowercase)
INSERT INTO ai_reminder (id, workspace_id, reminder_type, severity, target_product_id,
    title, subtitle, action_label, status, created_at) VALUES
('a4000000-0000-0000-0000-000000000001',
    '10000000-0000-0000-0000-000000000001',
    'ads_below_breakeven', 'critical',
    'e0000000-0000-0000-0000-000000000001',
    'Quảng cáo đang dưới điểm hoà vốn',
    'ROAS 2,8 / Hoà vốn 4,1',
    'Xử lý',
    'open', now() - interval '1 hour'),

('a4000000-0000-0000-0000-000000000002',
    '10000000-0000-0000-0000-000000000001',
    'stock_low', 'warning',
    'e0000000-0000-0000-0000-000000000002',
    'Tồn kho có thể hết trong 4 ngày',
    'Còn 76 sản phẩm',
    'Kiểm tra kho',
    'open', now() - interval '2 hours'),

('a4000000-0000-0000-0000-000000000003',
    '10000000-0000-0000-0000-000000000001',
    'missing_keywords', 'info',
    NULL,
    'Có thể cải thiện tiêu đề',
    '8 sản phẩm thiếu từ khoá quan trọng',
    'Tối ưu',
    'open', now() - interval '3 hours');
