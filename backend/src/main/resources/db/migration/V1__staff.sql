-- 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
CREATE TABLE sd_store (id INT PRIMARY KEY, revision BIGINT NOT NULL);
INSERT INTO sd_store VALUES (1,0);
CREATE TABLE sd_account (
 login VARCHAR(32) PRIMARY KEY, title VARCHAR(48) NOT NULL, team VARCHAR(32) NOT NULL,
 role_code VARCHAR(12) NOT NULL, pwd VARCHAR(100) NOT NULL, enabled BOOLEAN NOT NULL,
 version INT NOT NULL DEFAULT 1, CHECK(role_code IN ('admin','manager','staff'))
);
CREATE TABLE sd_month (
 ym CHAR(7) PRIMARY KEY, closed_by VARCHAR(32), closed_at DATETIME,
 net DECIMAL(22,2), fee DECIMAL(22,2)
);
CREATE TABLE sd_plan (
 ym CHAR(7) NOT NULL, login VARCHAR(32) NOT NULL, target DECIMAL(14,2) NOT NULL DEFAULT 0,
 rate DECIMAL(5,2) NOT NULL DEFAULT 0,
 PRIMARY KEY (ym,login), FOREIGN KEY (ym) REFERENCES sd_month(ym),
 FOREIGN KEY (login) REFERENCES sd_account(login), CHECK(rate BETWEEN 0 AND 100 AND target >= 0)
);
CREATE TABLE sd_entry (
 code VARCHAR(48) PRIMARY KEY, ym CHAR(7) NOT NULL, login VARCHAR(32) NOT NULL,
 memo VARCHAR(120) NOT NULL, amount DECIMAL(14,2) NOT NULL, rate DECIMAL(5,2) NOT NULL, fee DECIMAL(14,2) NOT NULL,
 state VARCHAR(12) NOT NULL, origin VARCHAR(48), creator VARCHAR(32) NOT NULL,
 created DATETIME NOT NULL, reviewer VARCHAR(32), reviewed DATETIME, reason VARCHAR(120),
 FOREIGN KEY (ym,login) REFERENCES sd_plan(ym,login), FOREIGN KEY (origin) REFERENCES sd_entry(code),
 INDEX(ym,state,created), CHECK ((origin IS NULL AND amount > 0) OR (origin IS NOT NULL AND amount < 0)),
 CHECK(state IN ('待复核','已通过','已退回','已冲销'))
);
CREATE TABLE sd_audit (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, actor VARCHAR(32) NOT NULL, event_name VARCHAR(32) NOT NULL,
 subject VARCHAR(64) NOT NULL, detail VARCHAR(360) NOT NULL, happened DATETIME NOT NULL
);
