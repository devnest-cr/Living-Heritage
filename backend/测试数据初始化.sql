-- ============================================
-- 非遗数字展馆 - 测试数据初始化脚本（修正版）
-- ============================================
-- 功能：创建测试用户、展品、传承人、展览等数据
-- 密码统一为：123456
-- ============================================

USE heritage_museum;

-- 临时禁用外键检查
SET FOREIGN_KEY_CHECKS = 0;

-- 清空现有测试数据（保留 ID=1 的 admin）
DELETE FROM reservation WHERE user_id > 1;
DELETE FROM favorite WHERE user_id > 1;
DELETE FROM content_comment WHERE user_id > 1;
DELETE FROM exhibition WHERE creator_id > 1;
DELETE FROM inheritor WHERE creator_id > 1;
DELETE FROM heritage_item WHERE creator_id > 1;
DELETE FROM visit_slot WHERE id > 0;
DELETE FROM sys_user WHERE id > 1;

-- 恢复外键检查
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================
-- 1. 创建测试用户
-- ============================================
-- 密码 123456 的 BCrypt 加密
-- $2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G

INSERT INTO sys_user (username, password, nickname, role, enabled, created_at, updated_at) VALUES
-- 审核员
('auditor01', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '审核员01', 'AUDITOR', true, NOW(), NOW()),
('auditor02', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '审核员02', 'AUDITOR', true, NOW(), NOW()),

-- 编辑员
('editor01', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '编辑员01', 'EDITOR', true, NOW(), NOW()),
('editor02', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '编辑员02', 'EDITOR', true, NOW(), NOW()),
('editor03', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '编辑员03', 'EDITOR', true, NOW(), NOW()),

-- 普通用户
('user01', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '用户01', 'USER', true, NOW(), NOW()),
('user02', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '用户02', 'USER', true, NOW(), NOW()),
('user03', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '用户03', 'USER', true, NOW(), NOW()),
('user04', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '用户04', 'USER', true, NOW(), NOW()),
('user05', '$2a$10$rZ8R6W4vZxC7qGN5LN6zEOR9IwkqMRzL6h9L3M.NQZxQ3hGR8vK3G', '用户05', 'USER', true, NOW(), NOW());

-- ============================================
-- 2. 创建展品数据（先创建需要用到的3个）
-- ============================================

-- 获取 editor01 的 ID
SET @editor01_id = (SELECT id FROM sys_user WHERE username = 'editor01');

-- 先插入需要在评论中使用的3个展品
INSERT INTO heritage_item (name, category_id, level, region, summary, content, status, view_count, creator_id, published_at, created_at, updated_at, version) VALUES
('景德镇手工制瓷技艺', 8, 'NATIONAL', '江西省景德镇市',
'景德镇陶瓷制作技艺是中国传统手工技艺的杰出代表，以其精湛的工艺和独特的艺术风格享誉世界。',
'<h2>历史渊源</h2><p>景德镇制瓷始于汉代，兴于唐宋，盛于明清。历经千年发展，形成了完整的制瓷体系。</p><h2>工艺流程</h2><p>包括选料、制坯、施釉、烧制等72道工序，每道工序都需要高超的技艺和丰富的经验。</p><h2>艺术特色</h2><p>景德镇瓷器以"白如玉、明如镜、薄如纸、声如磬"著称，代表了中国陶瓷艺术的最高水平。</p>',
'PUBLISHED', 156, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 30 DAY), NOW(), 1);

-- 获取刚插入的展品ID
SET @item1_id = LAST_INSERT_ID();

INSERT INTO heritage_item (name, category_id, level, region, summary, content, status, view_count, creator_id, published_at, created_at, updated_at, version) VALUES
('苏绣', 7, 'NATIONAL', '江苏省苏州市',
'苏绣是中国四大名绣之一，以针法细腻、色彩雅致著称，是江南文化的重要代表。',
'<h2>历史传承</h2><p>苏绣起源于春秋时期，距今已有2000多年历史。宋代达到高峰，形成了独特的艺术风格。</p><h2>技艺特点</h2><p>苏绣针法多达40余种，讲究"平、光、齐、匀"，图案秀丽，色彩雅致。</p><h2>代表作品</h2><p>《仕女图》《猫》等作品展现了苏绣的精湛技艺和艺术魅力。</p>',
'PUBLISHED', 234, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 25 DAY), NOW(), 1);

SET @item2_id = LAST_INSERT_ID();

INSERT INTO heritage_item (name, category_id, level, region, summary, content, status, view_count, creator_id, published_at, created_at, updated_at, version) VALUES
('古琴艺术', 2, 'NATIONAL', '中国',
'古琴是中国最古老的弹拨乐器之一，被联合国教科文组织列入人类非物质文化遗产代表作名录。',
'<h2>文化地位</h2><p>古琴在中国传统文化中居于重要地位，是文人修身养性的必备技艺，被誉为"琴棋书画"四艺之首。</p><h2>音乐特色</h2><p>古琴音域宽广，音色深沉，意蕴悠远，擅长表现高雅、恬静的意境。</p><h2>代表曲目</h2><p>《流水》《梅花三弄》《广陵散》等名曲流传千古，展现了古琴艺术的独特魅力。</p>',
'PUBLISHED', 312, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 15 DAY), NOW(), 1);

SET @item3_id = LAST_INSERT_ID();

-- 继续插入其他展品
INSERT INTO heritage_item (name, category_id, level, region, summary, content, status, view_count, creator_id, published_at, created_at, updated_at, version) VALUES
'宣纸是中国传统造纸技艺的瑰宝，有"千年寿纸"之称，是书画艺术的最佳载体。',
'<h2>历史沿革</h2><p>宣纸始于唐代，盛于明清。因产于宣州（今安徽宣城）而得名。</p><h2>制作工艺</h2><p>选用青檀树皮和沙田稻草为原料，经过浸泡、蒸煮、捣浆、抄纸等108道工序制成。</p><h2>独特品质</h2><p>宣纸具有"纸寿千年"的特点，质地柔韧，不蛀不腐，是书画创作和文献保存的理想用纸。</p>',
'PUBLISHED', 189, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 20 DAY), NOW(), 1),

-- 继续插入其他展品
INSERT INTO heritage_item (name, category_id, level, region, summary, content, status, view_count, creator_id, published_at, created_at, updated_at, version) VALUES
('宣纸制作技艺', 8, 'NATIONAL', '安徽省宣城市',
'昆曲被称为"百戏之祖"，是中国现存最古老的剧种之一，2001年被列入人类非物质文化遗产代表作名录。',
'<h2>历史发展</h2><p>昆曲起源于元末明初，形成于明代中叶，盛于清代。至今已有600多年历史。</p><h2>艺术特色</h2><p>唱腔婉转细腻，表演优美典雅，被称为"水磨调"。融诗词、歌唱、舞蹈、武术为一体。</p><h2>经典剧目</h2><p>《牡丹亭》《长生殿》《桃花扇》等剧目是昆曲艺术的代表作品。</p>',
'PUBLISHED', 278, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 10 DAY), NOW(), 1),

('春节', 10, 'NATIONAL', '中国',
'春节是中国最重要的传统节日，承载着中华民族深厚的文化底蕴和情感寄托。',
'<h2>节日起源</h2><p>春节起源于上古时代的岁首祭祀活动，距今已有4000多年历史。</p><h2>传统习俗</h2><p>包括贴春联、守岁、拜年、吃年夜饭、放鞭炮、舞龙舞狮等丰富多彩的活动。</p><h2>文化意义</h2><p>春节体现了中国人的家庭观念、团圆意识和对美好生活的向往。</p>',
'PUBLISHED', 456, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 5 DAY), NOW(), 1),

('端午节', 10, 'NATIONAL', '中国',
'端午节是中国传统节日，为了纪念爱国诗人屈原，2009年被联合国教科文组织列入人类非物质文化遗产代表作名录。',
'<h2>节日由来</h2><p>端午节源于古代百越人龙图腾崇拜，后融入纪念屈原等历史人物的内容。</p><h2>主要习俗</h2><p>吃粽子、赛龙舟、挂艾草、佩香囊等传统活动延续至今。</p><h2>文化价值</h2><p>端午节体现了中华民族的爱国主义精神和民族认同感。</p>',
'PUBLISHED', 389, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 3 DAY), NOW(), 1),

('中医针灸', 9, 'NATIONAL', '中国',
'针灸是中医学的重要组成部分，2010年被列入人类非物质文化遗产代表作名录。',
'<h2>理论基础</h2><p>针灸以阴阳五行、经络学说为理论基础，通过刺激穴位调节人体气血运行。</p><h2>治疗方法</h2><p>包括针刺和艾灸两种基本方法，能治疗多种疾病。</p><h2>现代发展</h2><p>针灸已传播到180多个国家和地区，成为国际认可的医疗手段。</p>',
'PUBLISHED', 267, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 8 DAY), NOW(), 1);

-- 创建草稿状态的展品
INSERT INTO heritage_item (name, category_id, level, region, summary, content, status, view_count, creator_id, created_at, updated_at, version) VALUES
('木版水印技艺', 7, 'NATIONAL', '江苏省南京市',
'木版水印是中国传统印刷技艺，能完美复制中国画的笔墨神韵。',
'<h2>技艺特点</h2><p>木版水印综合了绘画、雕刻、印刷等多种技艺，能够逼真再现中国画的艺术效果。</p>',
'DRAFT', 0, @editor01_id, NOW(), NOW(), 0),

('龙泉青瓷烧制技艺', 8, 'NATIONAL', '浙江省龙泉市',
'龙泉青瓷以其独特的釉色和造型闻名于世，是中国青瓷的代表。',
'<h2>历史传承</h2><p>龙泉青瓷始于三国，盛于宋代，有1700多年历史。</p>',
'DRAFT', 0, @editor01_id, NOW(), NOW(), 0);

-- ============================================
-- 3. 创建传承人数据
-- ============================================

INSERT INTO inheritor (name, level, region, birth_year, summary, content, status, view_count, creator_id, published_at, created_at, updated_at, version) VALUES
-- 已发布的传承人
('王文涛', 'NATIONAL', '江西省景德镇市', 1958,
'国家级非物质文化遗产代表性传承人，景德镇陶瓷制作技艺传承人，从事陶瓷艺术创作40余年。',
'<h2>个人简介</h2><p>王文涛，1958年生于景德镇陶瓷世家，自幼随父学艺。1982年毕业于景德镇陶瓷学院，后师从多位陶瓷大师。</p><h2>艺术成就</h2><p>擅长青花、粉彩等传统技法，作品多次获得国家级奖项。培养学徒50余人，为景德镇陶瓷技艺的传承做出了重要贡献。</p><h2>代表作品</h2><p>《盛世华章》《江山如画》等作品被多家博物馆收藏。</p>',
'PUBLISHED', 145, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 20 DAY), NOW(), 1),

('姚建萍', 'NATIONAL', '江苏省苏州市', 1967,
'国家级非物质文化遗产代表性传承人，苏绣大师，中国刺绣艺术大师。',
'<h2>成长经历</h2><p>姚建萍出生于刺绣世家，8岁开始学习刺绣。先后师从多位苏绣名家，形成了自己独特的艺术风格。</p><h2>艺术特色</h2><p>将传统苏绣技法与现代审美相结合，创造性地发展了乱针绣技法，作品富有立体感和现代气息。</p><h2>社会贡献</h2><p>创办刺绣研究所，培养了大批苏绣传承人。作品多次作为国礼赠送外国元首。</p>',
'PUBLISHED', 198, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 15 DAY), NOW(), 1),

('李泽湘', 'PROVINCIAL', '安徽省宣城市', 1962,
'省级非物质文化遗产代表性传承人，宣纸制作技艺传承人。',
'<h2>从业经历</h2><p>李泽湘自16岁开始从事宣纸制作，至今已有40余年。熟练掌握传统宣纸制作的全部工序。</p><h2>技艺传承</h2><p>坚守传统工艺，严格按照古法制作宣纸。同时注重创新，改进部分工序，提高了宣纸的质量。</p><h2>传承工作</h2><p>在当地开办培训班，向年轻人传授宣纸制作技艺，为传统技艺的延续做出了贡献。</p>',
'PUBLISHED', 112, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 10 DAY), NOW(), 1),

('龚一', 'NATIONAL', '江苏省南京市', 1941,
'国家级非物质文化遗产代表性传承人，古琴演奏家，中国音乐学院教授。',
'<h2>艺术生涯</h2><p>龚一先生自幼学习古琴，师从多位古琴名家。毕业于上海音乐学院，后长期从事古琴教学和研究工作。</p><h2>演奏特色</h2><p>演奏风格古朴端庄，注重对传统琴曲的挖掘和整理。录制了大量古琴音像资料，为古琴艺术的传播做出了重要贡献。</p><h2>教学成就</h2><p>培养了大批优秀古琴演奏人才，出版多部古琴教材，推动了古琴艺术的普及和发展。</p>',
'PUBLISHED', 223, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 8 DAY), NOW(), 1);

-- ============================================
-- 4. 创建展览数据
-- ============================================

INSERT INTO exhibition (name, subtitle, summary, content, start_date, end_date, status, view_count, creator_id, published_at, created_at, updated_at, version) VALUES
('匠心传承 - 中国传统技艺展', '感受千年技艺的魅力',
'本展览精选了景德镇制瓷、苏绣、宣纸制作等多项国家级非物质文化遗产代表性项目，全面展示中国传统技艺的精湛和深厚的文化底蕴。',
'<h2>展览简介</h2><p>本次展览汇集了来自全国各地的传统技艺精品，包括陶瓷、刺绣、造纸等多个门类，展现了中国工匠精神的传承与发展。</p><h2>展览亮点</h2><p>1. 展出景德镇青花瓷、粉彩瓷等代表作品50余件</p><p>2. 现场演示苏绣制作过程</p><p>3. 互动体验宣纸书写</p><h2>展览意义</h2><p>通过本次展览，让观众深入了解传统技艺，感受非遗文化的独特魅力，增强文化自信。</p>',
'2026-12-01', '2027-03-31', 'PUBLISHED', 589, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 18 DAY), NOW(), 1),

('韵律之美 - 传统音乐艺术展', '倾听来自历史的声音',
'本展览以古琴、昆曲等传统音乐艺术为主题，通过实物、音像、互动体验等多种形式，展现中国传统音乐的独特魅力。',
'<h2>展览内容</h2><p>展览分为古琴艺术、昆曲艺术、民族乐器三个部分，系统展示中国传统音乐的发展历程和艺术成就。</p><h2>精彩看点</h2><p>1. 展出明清时期古琴名器10余张</p><p>2. 播放经典昆曲剧目选段</p><p>3. 每周六下午古琴雅集活动</p><h2>参观指南</h2><p>展览位于二楼展厅，提供免费讲解服务（需提前预约）。</p>',
'2027-01-15', '2027-05-15', 'PUBLISHED', 423, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 10 DAY), NOW(), 1),

('节日中国 - 传统节日文化展', '体验传统节日的文化魅力',
'本展览以春节、端午、中秋等传统节日为主线，通过丰富的展品和互动体验，展现中国传统节日的文化内涵。',
'<h2>展览特色</h2><p>本次展览采用场景化展示方式，还原传统节日的氛围和习俗，让观众身临其境地感受传统文化。</p><h2>主要板块</h2><p>1. 春节文化区：展示春联、年画、剪纸等</p><p>2. 端午文化区：龙舟模型、香囊制作</p><p>3. 中秋文化区：月饼模具、赏月文化</p><h2>互动体验</h2><p>提供写春联、包粽子、做月饼等互动体验活动（周末开放）。</p>',
'2027-02-01', '2027-06-30', 'PUBLISHED', 512, @editor01_id, NOW(), DATE_SUB(NOW(), INTERVAL 5 DAY), NOW(), 1);

-- ============================================
-- 5. 创建预约时段
-- ============================================

INSERT INTO visit_slot (visit_date, start_time, end_time, capacity, reserved, enabled, created_at, updated_at) VALUES
-- 本周的时段
(CURDATE() + INTERVAL 1 DAY, '09:00', '10:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 1 DAY, '10:00', '11:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 1 DAY, '14:00', '15:00', 25, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 1 DAY, '15:00', '16:00', 25, 0, true, NOW(), NOW()),

(CURDATE() + INTERVAL 2 DAY, '09:00', '10:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 2 DAY, '10:00', '11:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 2 DAY, '14:00', '15:00', 25, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 2 DAY, '15:00', '16:00', 25, 0, true, NOW(), NOW()),

(CURDATE() + INTERVAL 3 DAY, '09:00', '10:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 3 DAY, '10:00', '11:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 3 DAY, '14:00', '15:00', 25, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 3 DAY, '15:00', '16:00', 25, 0, true, NOW(), NOW()),

-- 下周的时段
(CURDATE() + INTERVAL 7 DAY, '09:00', '10:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 7 DAY, '10:00', '11:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 7 DAY, '14:00', '15:00', 25, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 7 DAY, '15:00', '16:00', 25, 0, true, NOW(), NOW()),

(CURDATE() + INTERVAL 8 DAY, '09:00', '10:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 8 DAY, '10:00', '11:00', 20, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 8 DAY, '14:00', '15:00', 25, 0, true, NOW(), NOW()),
(CURDATE() + INTERVAL 8 DAY, '15:00', '16:00', 25, 0, true, NOW(), NOW());

-- ============================================
-- 6. 创建评论数据
-- ============================================

-- 获取普通用户 ID
SET @user01_id = (SELECT id FROM sys_user WHERE username = 'user01');
SET @user02_id = (SELECT id FROM sys_user WHERE username = 'user02');
SET @user03_id = (SELECT id FROM sys_user WHERE username = 'user03');

INSERT INTO content_comment (content_type, target_id, content, status, user_id, created_at, updated_at) VALUES
('ITEM', @item1_id, '景德镇瓷器真的太精美了，每一件都是艺术品！', 'VISIBLE', @user01_id, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),
('ITEM', @item1_id, '看完这个介绍，更加敬佩传统工匠的技艺和匠心。', 'VISIBLE', @user02_id, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
('ITEM', @item1_id, '希望这门技艺能够一直传承下去，不要失传。', 'VISIBLE', @user03_id, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),

('ITEM', @item2_id, '苏绣太美了！针法细腻，色彩雅致，真是艺术珍品。', 'VISIBLE', @user01_id, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
('ITEM', @item2_id, '小时候看过奶奶绣花，现在看到这些作品倍感亲切。', 'VISIBLE', @user03_id, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),

('ITEM', @item3_id, '古琴的音色真的很有韵味，让人心静。', 'VISIBLE', @user02_id, DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY)),
('ITEM', @item3_id, '想学古琴，不知道哪里可以学？', 'VISIBLE', @user01_id, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ============================================
-- 7. 创建收藏数据
-- ============================================

INSERT INTO favorite (content_type, target_id, user_id, created_at) VALUES
('ITEM', @item1_id, @user01_id, DATE_SUB(NOW(), INTERVAL 7 DAY)),
('ITEM', @item2_id, @user01_id, DATE_SUB(NOW(), INTERVAL 5 DAY)),
('ITEM', @item3_id, @user01_id, DATE_SUB(NOW(), INTERVAL 3 DAY)),

('ITEM', @item1_id, @user02_id, DATE_SUB(NOW(), INTERVAL 6 DAY)),
('ITEM', @item3_id, @user02_id, DATE_SUB(NOW(), INTERVAL 2 DAY)),

('ITEM', @item2_id, @user03_id, DATE_SUB(NOW(), INTERVAL 4 DAY));

-- ============================================
-- 完成并显示统计信息
-- ============================================

SELECT '========================================' AS info;
SELECT '测试数据初始化完成！' AS info;
SELECT '========================================' AS info;

SELECT '创建的测试账号（密码统一为：123456）' AS info;
SELECT 'auditor01, auditor02 - 审核员 (AUDITOR)' AS info;
SELECT 'editor01, editor02, editor03 - 编辑员 (EDITOR)' AS info;
SELECT 'user01, user02, user03, user04, user05 - 普通用户 (USER)' AS info;

SELECT '========================================' AS info;
SELECT CONCAT('展品：', COUNT(*), ' 个') AS info FROM heritage_item;
SELECT CONCAT('传承人：', COUNT(*), ' 位') AS info FROM inheritor;
SELECT CONCAT('展览：', COUNT(*), ' 个') AS info FROM exhibition;
SELECT CONCAT('预约时段：', COUNT(*), ' 个') AS info FROM visit_slot;
SELECT CONCAT('评论：', COUNT(*), ' 条') AS info FROM content_comment;
SELECT CONCAT('收藏：', COUNT(*), ' 条') AS info FROM favorite;
SELECT '========================================' AS info;
SELECT '现在可以使用以上账号登录系统了！' AS info;
SELECT '管理员账号：admin / admin123456' AS info;
SELECT '========================================' AS info;
