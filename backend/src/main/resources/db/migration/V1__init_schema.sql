CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE SEQUENCE markets_seq          START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE categories_seq       START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE products_seq         START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE market_products_seq  START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE price_history_seq    START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE users_seq            START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE refresh_tokens_seq   START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE user_favourites_seq  START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE price_alerts_seq     START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE scrape_logs_seq      START WITH 1 INCREMENT BY 50;

CREATE TABLE markets (
    id           BIGINT PRIMARY KEY DEFAULT nextval('markets_seq'),
    name         VARCHAR(100) NOT NULL,
    slug         VARCHAR(100) NOT NULL UNIQUE,
    logo_url     VARCHAR(500),
    website_url  VARCHAR(500),
    store_label  VARCHAR(200),
    brand_color  VARCHAR(7),
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE categories (
    id             BIGINT PRIMARY KEY DEFAULT nextval('categories_seq'),
    name           VARCHAR(150) NOT NULL,
    slug           VARCHAR(150) NOT NULL UNIQUE,
    icon_url       VARCHAR(500),
    parent_id      BIGINT REFERENCES categories (id) ON DELETE CASCADE,
    display_order  INT          NOT NULL DEFAULT 0
);
CREATE INDEX idx_categories_parent ON categories (parent_id);

CREATE TABLE products (
    id               BIGINT PRIMARY KEY DEFAULT nextval('products_seq'),
    name             VARCHAR(400)  NOT NULL,
    slug             VARCHAR(450)  NOT NULL UNIQUE,
    description      TEXT,
    brand            VARCHAR(150),
    category_id      BIGINT REFERENCES categories (id) ON DELETE SET NULL,
    image_url        VARCHAR(1000),
    image_source     VARCHAR(20) CHECK (image_source IN ('AUTO', 'MANUAL')),
    barcode          VARCHAR(50),
    match_key        VARCHAR(450),
    search_key       TEXT,
    quantity         VARCHAR(50),
    min_price        NUMERIC(12, 2),
    max_price        NUMERIC(12, 2),
    offer_count      INT           NOT NULL DEFAULT 0,
    max_discount     INT,
    savings          NUMERIC(12, 2) GENERATED ALWAYS AS (max_price - min_price) STORED,
    category_locked  BOOLEAN       NOT NULL DEFAULT FALSE,
    name_locked      BOOLEAN       NOT NULL DEFAULT FALSE,
    match_locked     BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_products_category    ON products (category_id);
CREATE INDEX idx_products_match_key   ON products (match_key);
CREATE INDEX idx_products_min_price   ON products (min_price);
CREATE INDEX idx_products_created_at  ON products (created_at DESC);
CREATE INDEX idx_products_savings     ON products (savings DESC NULLS LAST);
CREATE INDEX idx_products_offer_count ON products (offer_count);
CREATE INDEX idx_products_name_trgm       ON products USING gin (lower(name) gin_trgm_ops);
CREATE INDEX idx_products_search_key_trgm ON products USING gin (search_key gin_trgm_ops);

CREATE TABLE market_products (
    id                   BIGINT PRIMARY KEY DEFAULT nextval('market_products_seq'),
    product_id           BIGINT        NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    market_id            BIGINT        NOT NULL REFERENCES markets (id) ON DELETE CASCADE,
    external_id          VARCHAR(450)  NOT NULL,
    market_product_name  VARCHAR(450)  NOT NULL,
    raw_category         VARCHAR(300),
    unit                 VARCHAR(50),
    unit_price_text      VARCHAR(150),
    current_price        NUMERIC(12, 2) NOT NULL,
    previous_price       NUMERIC(12, 2),
    regular_price        NUMERIC(12, 2),
    discount_percent     INT,
    promo_label          VARCHAR(150),
    promo_ends_on        DATE,
    price_changed_at     TIMESTAMPTZ,
    last_scraped_at      TIMESTAMPTZ,
    is_available         BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_market_products_product_market UNIQUE (product_id, market_id),
    CONSTRAINT uq_market_products_market_external UNIQUE (market_id, external_id)
);
CREATE INDEX idx_market_products_market ON market_products (market_id);

CREATE TABLE price_history (
    id                 BIGINT PRIMARY KEY DEFAULT nextval('price_history_seq'),
    market_product_id  BIGINT         NOT NULL REFERENCES market_products (id) ON DELETE CASCADE,
    price              NUMERIC(12, 2) NOT NULL,
    recorded_at        TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_price_history_mp_recorded ON price_history (market_product_id, recorded_at);
CREATE INDEX idx_price_history_recorded    ON price_history (recorded_at);

CREATE TABLE users (
    id              BIGINT PRIMARY KEY DEFAULT nextval('users_seq'),
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    first_name      VARCHAR(100) NOT NULL,
    last_name       VARCHAR(100) NOT NULL,
    role            VARCHAR(20)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    email_verified  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE refresh_tokens (
    id          BIGINT PRIMARY KEY DEFAULT nextval('refresh_tokens_seq'),
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked     BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

CREATE TABLE user_favourites (
    id          BIGINT PRIMARY KEY DEFAULT nextval('user_favourites_seq'),
    user_id     BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    product_id  BIGINT      NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    added_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_user_favourites UNIQUE (user_id, product_id)
);

CREATE TABLE price_alerts (
    id                   BIGINT PRIMARY KEY DEFAULT nextval('price_alerts_seq'),
    user_id              BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    product_id           BIGINT         NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    market_id            BIGINT REFERENCES markets (id) ON DELETE CASCADE,
    target_price         NUMERIC(12, 2) NOT NULL CHECK (target_price > 0),
    is_active            BOOLEAN        NOT NULL DEFAULT TRUE,
    triggered_at         TIMESTAMPTZ,
    triggered_price      NUMERIC(12, 2),
    triggered_market_id  BIGINT REFERENCES markets (id) ON DELETE SET NULL,
    seen                 BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX idx_price_alerts_user   ON price_alerts (user_id);
CREATE INDEX idx_price_alerts_active ON price_alerts (product_id) WHERE is_active;

CREATE TABLE scrape_logs (
    id                BIGINT PRIMARY KEY DEFAULT nextval('scrape_logs_seq'),
    market_id         BIGINT      NOT NULL REFERENCES markets (id) ON DELETE CASCADE,
    started_at        TIMESTAMPTZ NOT NULL,
    finished_at       TIMESTAMPTZ,
    status            VARCHAR(20) NOT NULL CHECK (status IN ('RUNNING', 'SUCCESS', 'FAILED')),
    trigger_type      VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED' CHECK (trigger_type IN ('SCHEDULED', 'MANUAL')),
    products_scraped  INT         NOT NULL DEFAULT 0,
    products_created  INT         NOT NULL DEFAULT 0,
    prices_changed    INT         NOT NULL DEFAULT 0,
    error_message     TEXT
);
CREATE INDEX idx_scrape_logs_market_started ON scrape_logs (market_id, started_at DESC);

INSERT INTO markets (name, slug, website_url, store_label, brand_color) VALUES
    ('Веро',     'vero',     'https://www.vero.com.mk',    'Веро 4 - Битола',   '#EB6834'),
    ('Рамстор',  'ramstore', 'https://ramstore.com.mk',    'Рамстор Охрид',     '#1BAF7A'),
    ('Кам',      'kam',      'https://kam.com.mk',         'Кам Битола 1',      '#EDA100'),
    ('Зур',      'zur',      'https://zurmarket.mk',       'Зур Ѓорче Петров',  '#2A78D6');

INSERT INTO categories (name, slug, parent_id, display_order) VALUES
    ('Овошје и зеленчук',          'ovoshje-zelenchuk',  NULL, 1),
    ('Млечни производи и јајца',   'mlechni-proizvodi',  NULL, 2),
    ('Месо и деликатеси',          'meso-delikatesi',    NULL, 3),
    ('Риба и морска храна',        'riba-morsko',        NULL, 4),
    ('Леб и пецива',               'leb-peciva',         NULL, 5),
    ('Намирници',                  'namirnici',          NULL, 6),
    ('Благо и грицки',             'slatki-grickalki',   NULL, 7),
    ('Безалкохолни пијалоци',      'pijaloci',           NULL, 8),
    ('Кафе и чај',                 'kafe-chaj',          NULL, 9),
    ('Алкохолни пијалоци',         'alkohol',            NULL, 10),
    ('Замрзната храна',            'zamrznata-hrana',    NULL, 11),
    ('Здрава храна',               'zdrava-hrana',       NULL, 12),
    ('Бебе програм',               'bebe',               NULL, 13),
    ('Лична хигиена и козметика',  'lichna-higiena',     NULL, 14),
    ('Куќна хигиена',              'kukjna-higiena',     NULL, 15),
    ('Миленици',                   'milenici',           NULL, 16),
    ('Дом и друго',                'dom-drugo',          NULL, 17);

INSERT INTO categories (name, slug, parent_id, display_order)
SELECT v.name, v.slug, p.id, v.ord
FROM (VALUES
    ('Свежо овошје',                    'svezho-ovoshje',        'ovoshje-zelenchuk', 1),
    ('Свеж зеленчук',                   'svezh-zelenchuk',       'ovoshje-zelenchuk', 2),
    ('Суво овошје и јаткасти плодови',  'suvo-ovoshje-jatki',    'ovoshje-zelenchuk', 3),
    ('Зимница и конзервиран зеленчук',  'zimnica',               'ovoshje-zelenchuk', 4),
    ('Млеко',                           'mleko',                 'mlechni-proizvodi', 1),
    ('Јогурт и кисело млеко',           'jogurt',                'mlechni-proizvodi', 2),
    ('Сирење и кашкавал',               'sirenje-kashkaval',     'mlechni-proizvodi', 3),
    ('Путер, павлака и маргарин',       'puter-pavlaka',         'mlechni-proizvodi', 4),
    ('Млечни десерти и пудинзи',        'mlechni-deserti',       'mlechni-proizvodi', 5),
    ('Јајца',                           'jajca',                 'mlechni-proizvodi', 6),
    ('Свежо месо',                      'svezho-meso',           'meso-delikatesi', 1),
    ('Колбаси и салами',                'kolbasi-salami',        'meso-delikatesi', 2),
    ('Шунка и пршута',                  'shunka-prshuta',        'meso-delikatesi', 3),
    ('Виршли',                          'virshli',               'meso-delikatesi', 4),
    ('Паштети',                         'pashteti',              'meso-delikatesi', 5),
    ('Конзервирана риба',               'konzervirana-riba',     'riba-morsko', 1),
    ('Свежа и замрзната риба',          'zamrznata-riba',        'riba-morsko', 2),
    ('Леб',                             'leb',                   'leb-peciva', 1),
    ('Тост и двопек',                   'tost-dvopek',           'leb-peciva', 2),
    ('Кроасани и пецива',               'kroasani-peciva',       'leb-peciva', 3),
    ('Тесто и кори',                    'testo-kori',            'leb-peciva', 4),
    ('Брашно и квасец',                 'brashno',               'namirnici', 1),
    ('Шеќер и засладувачи',             'sheker',                'namirnici', 2),
    ('Ориз и мешунки',                  'oriz-meshunki',         'namirnici', 3),
    ('Тестенини',                       'testenini',             'namirnici', 4),
    ('Масло и оцет',                    'maslo-ocet',            'namirnici', 5),
    ('Зачини и сол',                    'zachini',               'namirnici', 6),
    ('Сосови, кечап и мајонез',         'sosovi',                'namirnici', 7),
    ('Супи и готови јадења',            'supi',                  'namirnici', 8),
    ('Конзервирана храна',              'konzervirana-hrana',    'namirnici', 9),
    ('Мед, џем и намази',               'med-dzem-namazi',       'namirnici', 10),
    ('Житарки и мусли',                 'zhitarki',              'namirnici', 11),
    ('Додатоци за колачи',              'dodatoci-kolachi',      'namirnici', 12),
    ('Чоколади',                        'chokoladi',             'slatki-grickalki', 1),
    ('Бонбони и мастики',               'bonboni',               'slatki-grickalki', 2),
    ('Бисквити и колачи',               'biskviti-kolachi',      'slatki-grickalki', 3),
    ('Наполитанки и барови',            'napolitanki',           'slatki-grickalki', 4),
    ('Чипс и флипс',                    'chips-flips',           'slatki-grickalki', 5),
    ('Крекери и стапчиња',              'krekeri',               'slatki-grickalki', 6),
    ('Сладолед',                        'sladoled',              'slatki-grickalki', 7),
    ('Вода',                            'voda',                  'pijaloci', 1),
    ('Газирани сокови',                 'gazirani-sokovi',       'pijaloci', 2),
    ('Негазирани сокови',               'negazirani-sokovi',     'pijaloci', 3),
    ('Енергетски пијалоци',             'energetski',            'pijaloci', 4),
    ('Ладен чај',                       'laden-chaj',            'pijaloci', 5),
    ('Кафе',                            'kafe',                  'kafe-chaj', 1),
    ('Инстант кафе',                    'instant-kafe',          'kafe-chaj', 2),
    ('Кафе капсули',                    'kafe-kapsuli',          'kafe-chaj', 3),
    ('Чај',                             'chaj',                  'kafe-chaj', 4),
    ('Какао и топли напитоци',          'kakao',                 'kafe-chaj', 5),
    ('Пиво',                            'pivo',                  'alkohol', 1),
    ('Вино',                            'vino',                  'alkohol', 2),
    ('Ракија',                          'rakija',                'alkohol', 3),
    ('Виски',                           'viski',                 'alkohol', 4),
    ('Вотка и џин',                     'votka-dzin',            'alkohol', 5),
    ('Ликери, аперитиви и коктели',     'likeri',                'alkohol', 6),
    ('Замрзнат зеленчук',               'zamrznat-zelenchuk',    'zamrznata-hrana', 1),
    ('Пица и замрзнато тесто',          'pica-zamrznato-testo',  'zamrznata-hrana', 2),
    ('Панирани производи',              'panirani',              'zamrznata-hrana', 3),
    ('Протеински производи',            'proteinski',            'zdrava-hrana', 1),
    ('Растителни напитоци',             'rastitelni-napitoci',   'zdrava-hrana', 2),
    ('Без глутен и диетални',           'bez-gluten',            'zdrava-hrana', 3),
    ('Суперхрана и семки',              'semki',                 'zdrava-hrana', 4),
    ('Додатоци во исхрана',             'dodatoci-ishrana',      'zdrava-hrana', 5),
    ('Пелени',                          'peleni',                'bebe', 1),
    ('Бебешка храна',                   'bebeshka-hrana',        'bebe', 2),
    ('Бебешка нега',                    'bebeshka-nega',         'bebe', 3),
    ('Шампони и регенератори',          'shamponi',              'lichna-higiena', 1),
    ('Туширање и сапуни',               'tushiranje',            'lichna-higiena', 2),
    ('Дезодоранси',                     'dezodoransi',           'lichna-higiena', 3),
    ('Орална хигиена',                  'oralna-higiena',        'lichna-higiena', 4),
    ('Бричење',                         'brichenje',             'lichna-higiena', 5),
    ('Интимна хигиена',                 'zhenska-higiena',       'lichna-higiena', 6),
    ('Нега на кожа и шминка',           'nega-koza',             'lichna-higiena', 7),
    ('Боја и нега за коса',             'boja-kosa',             'lichna-higiena', 8),
    ('Парфеми',                         'parfemi',               'lichna-higiena', 9),
    ('Марамици и памук',                'maramici',              'lichna-higiena', 10),
    ('Детергенти за перење',            'deterdzenti',           'kukjna-higiena', 1),
    ('Омекнувачи',                      'omeknuvachi',           'kukjna-higiena', 2),
    ('Средства за садови',              'sadovi',                'kukjna-higiena', 3),
    ('Средства за чистење',             'chistenje',             'kukjna-higiena', 4),
    ('Тоалетна хартија и салфети',      'hartija',               'kukjna-higiena', 5),
    ('Освежувачи',                      'osvezhuvachi',          'kukjna-higiena', 6),
    ('Вреќи, фолии и сунѓери',          'vrekji-folii',          'kukjna-higiena', 7),
    ('Против инсекти',                  'insekti',               'kukjna-higiena', 8),
    ('Храна за мачки',                  'hrana-mache',           'milenici', 1),
    ('Храна за кучиња',                 'hrana-kuche',           'milenici', 2),
    ('Опрема за миленици',              'milenici-oprema',       'milenici', 3),
    ('Батерии и сијалици',              'baterii-sijalici',      'dom-drugo', 1),
    ('Кујнски прибор',                  'kujnski-pribor',        'dom-drugo', 2),
    ('Цигари и тутун',                  'tutun',                 'dom-drugo', 3),
    ('Книги и канцелариски материјал',  'knigi-kancelarija',     'dom-drugo', 4),
    ('Сезонски, играчки и декорации',   'sezonski',              'dom-drugo', 5),
    ('Облека и текстил',                'obleka-tekstil',        'dom-drugo', 6),
    ('Дом и градина',                   'dom-gradina',           'dom-drugo', 7),
    ('Мали апарати',                    'mali-aparati',          'dom-drugo', 8),
    ('Авто опрема',                     'avto-oprema',           'dom-drugo', 9),
    ('Останато',                        'ostanato',              'dom-drugo', 99)
) AS v (name, slug, parent_slug, ord)
JOIN categories p ON p.slug = v.parent_slug;
