CREATE TABLE scan_results (
    id BIGSERIAL PRIMARY KEY,
    url TEXT NOT NULL,
    status VARCHAR(32),
    ip_address VARCHAR(50),
    server TEXT,
    waf_detected TEXT,
    cookies TEXT,
    cookie_findings TEXT,
    php_version VARCHAR(50),
    php_info TEXT,
    wp_config TEXT,
    wp_version VARCHAR(50),
    wp_version_status VARCHAR(50),
    readme TEXT,
    sitemap TEXT,
    wp_json_url TEXT,
    wp_json_oembed_url TEXT,
    wp_json_oembed_info TEXT,
    robots_txt TEXT,
    user_registration_enabled BOOLEAN DEFAULT FALSE,
    user_registration TEXT,
    wp_cron_enabled BOOLEAN DEFAULT FALSE,
    wp_cron TEXT,
    wp_cron_vulnerable TEXT,
    xmlrpc_enabled BOOLEAN DEFAULT FALSE,
    xmlrpc_multicall_enabled BOOLEAN DEFAULT FALSE,
    xmlrpc_url TEXT,
    mu_plugins_enabled BOOLEAN DEFAULT FALSE,
    mu_plugins_path TEXT,
    directory_listing BOOLEAN DEFAULT FALSE,
    directory_listing_paths TEXT,
    full_path_disclosure BOOLEAN DEFAULT FALSE,
    exposed_logs BOOLEAN DEFAULT FALSE,
    exposed_logs_paths TEXT,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    duration_seconds BIGINT,
    total_requests INT,
    requests_per_second INT,
    security_score INT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE scan_logs (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    level VARCHAR(16) NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE scan_headers (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    header_name VARCHAR(255) NOT NULL,
    header_value TEXT
);

CREATE TABLE scan_users (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    username VARCHAR(255) NOT NULL,
    display_name VARCHAR(255)
);

CREATE TABLE scan_robots_entries (
    id BIGSERIAL PRIMARY KEY,
    scan_result_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    directive VARCHAR(20),
    value VARCHAR(255),
    critical BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE scan_fpd_findings (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    path TEXT NOT NULL,
    pattern_matched TEXT,
    snippet TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE db_dump_findings (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    url TEXT,
    http_status INT,
    content_length BIGINT,
    looks_like_database_dump BOOLEAN NOT NULL DEFAULT FALSE,
    detection_reason VARCHAR(500),
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE scan_exposed_logs (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    path TEXT NOT NULL,
    url TEXT NOT NULL,
    http_status INT,
    snippet TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE scan_exposed_env (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    path TEXT NOT NULL,
    url TEXT NOT NULL,
    http_status INT,
    snippet TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE scan_exposed_dev_files (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    path TEXT NOT NULL,
    url TEXT NOT NULL,
    http_status INT,
    snippet TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE scan_plugins (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255),
    version VARCHAR(50),
    url TEXT,
    repo_url TEXT,
    readme_url TEXT
);

CREATE TABLE scan_themes (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255),
    version VARCHAR(50),
    active BOOLEAN DEFAULT FALSE,
    url TEXT
);

CREATE TABLE scan_vulnerabilities (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES scan_results(id) ON DELETE CASCADE,
    plugin_id BIGINT REFERENCES scan_plugins(id) ON DELETE CASCADE,
    theme_id BIGINT REFERENCES scan_themes(id) ON DELETE CASCADE,
    core BOOLEAN DEFAULT FALSE,
    title TEXT NOT NULL,
    cve_id VARCHAR(50),
    rating VARCHAR(20),
    score NUMERIC(4,2),
    published_at TIMESTAMP
);

CREATE TABLE scan_vulnerability_references (
    id BIGSERIAL PRIMARY KEY,
    vulnerability_id BIGINT NOT NULL REFERENCES scan_vulnerabilities(id) ON DELETE CASCADE,
    url TEXT NOT NULL
);
