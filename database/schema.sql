CREATE DATABASE IF NOT EXISTS smart_exam_course
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE smart_exam_course;

CREATE TABLE IF NOT EXISTS sys_user (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  username    VARCHAR(50)  NOT NULL COMMENT '登录账号',
  password    VARCHAR(100) NOT NULL COMMENT '密码（BCrypt）',
  real_name   VARCHAR(50)  NOT NULL COMMENT '姓名',
  role        VARCHAR(20)  NOT NULL COMMENT '角色：ADMIN/TEACHER/STUDENT',
  email       VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  phone       VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  last_login  DATETIME     DEFAULT NULL COMMENT '最近登录时间',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  KEY idx_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS sys_class (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  name       VARCHAR(50) NOT NULL COMMENT '班级名称',
  grade      VARCHAR(20) DEFAULT NULL COMMENT '年级',
  major      VARCHAR(50) DEFAULT NULL COMMENT '专业',
  teacher_id BIGINT      DEFAULT NULL COMMENT '辅导员/任课教师',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_class_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班级表';

CREATE TABLE IF NOT EXISTS class_student (
  id         BIGINT   NOT NULL AUTO_INCREMENT,
  class_id   BIGINT   NOT NULL,
  student_id BIGINT   NOT NULL,
  joined_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_class_student (class_id, student_id),
  KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班级学生关系表';

CREATE TABLE IF NOT EXISTS subject (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  name        VARCHAR(60) NOT NULL COMMENT '科目名称',
  code        VARCHAR(30) NOT NULL COMMENT '科目编码',
  description VARCHAR(500) DEFAULT NULL COMMENT '说明',
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_subject_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='科目表';

CREATE TABLE IF NOT EXISTS knowledge_point (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  subject_id BIGINT      NOT NULL,
  name       VARCHAR(80) NOT NULL COMMENT '知识点名称',
  parent_id  BIGINT      NOT NULL DEFAULT 0 COMMENT '上级知识点，0为根',
  weight     DECIMAL(5,2) NOT NULL DEFAULT 1.00 COMMENT '组卷权重',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_kp_subject (subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识点表';

CREATE TABLE IF NOT EXISTS question (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  subject_id  BIGINT      NOT NULL,
  kp_id       BIGINT      DEFAULT NULL COMMENT '主知识点',
  type        VARCHAR(20) NOT NULL COMMENT 'SINGLE/MULTI/JUDGE/BLANK/SHORT',
  stem        TEXT        NOT NULL COMMENT '题干',
  options     TEXT        DEFAULT NULL COMMENT '选项JSON数组',
  answer      TEXT        DEFAULT NULL COMMENT '标准答案',
  analysis    TEXT        DEFAULT NULL COMMENT '解析',
  difficulty  TINYINT     NOT NULL DEFAULT 3 COMMENT '难度1-5',
  score       DECIMAL(5,1) NOT NULL DEFAULT 2.0 COMMENT '建议分值',
  source      VARCHAR(20) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/IMPORT/AI',
  status      TINYINT     NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  creator_id  BIGINT      DEFAULT NULL,
  used_count  INT         NOT NULL DEFAULT 0 COMMENT '被使用次数',
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_q_subject (subject_id),
  KEY idx_q_type (type),
  KEY idx_q_kp (kp_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目表';

CREATE TABLE IF NOT EXISTS paper (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  title          VARCHAR(120) NOT NULL,
  subject_id     BIGINT      NOT NULL,
  total_score    DECIMAL(6,1) NOT NULL DEFAULT 100.0,
  duration       INT         NOT NULL DEFAULT 90 COMMENT '考试时长（分钟）',
  question_count INT         NOT NULL DEFAULT 0,
  strategy       TEXT        DEFAULT NULL COMMENT '组卷策略JSON',
  creator_id     BIGINT      DEFAULT NULL,
  status         TINYINT     NOT NULL DEFAULT 1 COMMENT '1可用 0删除',
  created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_p_subject (subject_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='试卷表';

CREATE TABLE IF NOT EXISTS paper_question (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  paper_id    BIGINT      NOT NULL,
  question_id BIGINT      NOT NULL,
  score       DECIMAL(5,1) NOT NULL,
  sort        INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_paper_question (paper_id, question_id),
  KEY idx_pq_paper (paper_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='试卷题目关系表';

CREATE TABLE IF NOT EXISTS exam (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  paper_id   BIGINT       NOT NULL,
  title      VARCHAR(120) NOT NULL,
  class_id   BIGINT       NOT NULL,
  start_time DATETIME     NOT NULL,
  end_time   DATETIME     NOT NULL,
  duration   INT          NOT NULL DEFAULT 90 COMMENT '允许作答时长（分钟）',
  status     TINYINT      NOT NULL DEFAULT 0 COMMENT '0草稿 1已发布 2进行中 3已结束',
  anti_cheat TEXT         DEFAULT NULL COMMENT '防作弊配置JSON',
  creator_id BIGINT       DEFAULT NULL,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_e_class (class_id),
  KEY idx_e_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试表';

CREATE TABLE IF NOT EXISTS exam_record (
  id               BIGINT      NOT NULL AUTO_INCREMENT,
  exam_id          BIGINT      NOT NULL,
  student_id       BIGINT      NOT NULL,
  class_id         BIGINT      DEFAULT NULL,
  start_time       DATETIME    DEFAULT NULL,
  submit_time      DATETIME    DEFAULT NULL,
  status           TINYINT     NOT NULL DEFAULT 0 COMMENT '0作答中 1待阅卷 2已阅卷 3超时未交',
  objective_score  DECIMAL(6,1) NOT NULL DEFAULT 0.0,
  subjective_score DECIMAL(6,1) NOT NULL DEFAULT 0.0,
  total_score      DECIMAL(6,1) NOT NULL DEFAULT 0.0,
  switch_count     INT         NOT NULL DEFAULT 0 COMMENT '切屏次数',
  duration_sec     INT         NOT NULL DEFAULT 0,
  created_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_exam_student (exam_id, student_id),
  KEY idx_r_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试记录表';

CREATE TABLE IF NOT EXISTS answer_record (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  record_id     BIGINT      NOT NULL,
  exam_id       BIGINT      NOT NULL,
  question_id   BIGINT      NOT NULL,
  content       TEXT        DEFAULT NULL COMMENT '学生作答',
  score         DECIMAL(5,1) DEFAULT NULL,
  auto_scored   TINYINT     NOT NULL DEFAULT 1 COMMENT '1自动判分 0人工',
  graded_by     BIGINT      DEFAULT NULL,
  graded_at     DATETIME    DEFAULT NULL,
  comment       VARCHAR(500) DEFAULT NULL COMMENT '评语',
  ai_confidence DECIMAL(4,2) DEFAULT NULL COMMENT 'AI评分置信度',
  PRIMARY KEY (id),
  UNIQUE KEY uk_record_question (record_id, question_id),
  KEY idx_a_exam (exam_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='作答明细表';

CREATE TABLE IF NOT EXISTS llm_task (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  task_type  VARCHAR(30) NOT NULL COMMENT 'GENERATE_QUESTION/GRADE/REPORT/CHAT',
  user_id    BIGINT      DEFAULT NULL,
  ref_type   VARCHAR(30) DEFAULT NULL,
  ref_id     BIGINT      DEFAULT NULL,
  prompt     TEXT        DEFAULT NULL,
  response   TEXT        DEFAULT NULL,
  model      VARCHAR(50) DEFAULT NULL,
  status     TINYINT     NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
  latency_ms INT         NOT NULL DEFAULT 0,
  fallback   TINYINT     NOT NULL DEFAULT 0 COMMENT '1本地兜底',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_llm_type (task_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='大模型调用记录表';

CREATE TABLE IF NOT EXISTS ai_chat_message (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  session_id VARCHAR(64) NOT NULL,
  user_id    BIGINT      NOT NULL,
  role       VARCHAR(10) NOT NULL COMMENT 'user/assistant',
  content    TEXT        NOT NULL,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_chat_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='智能助手消息表';

CREATE TABLE IF NOT EXISTS operation_log (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  user_id    BIGINT      DEFAULT NULL,
  username   VARCHAR(50) DEFAULT NULL,
  action     VARCHAR(60) DEFAULT NULL,
  detail     VARCHAR(500) DEFAULT NULL,
  ip         VARCHAR(50) DEFAULT NULL,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_log_time (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

CREATE TABLE IF NOT EXISTS notice (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  title      VARCHAR(120) NOT NULL,
  content    TEXT        NOT NULL,
  author_id  BIGINT      DEFAULT NULL,
  status     TINYINT     NOT NULL DEFAULT 1,
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告表';
