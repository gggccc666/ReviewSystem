
-- Run with the target database selected. Requires MySQL 8.0.16+.
CREATE TABLE IF NOT EXISTS account (
    owner VARCHAR(32) COLLATE utf8mb4_bin PRIMARY KEY,
    credential VARCHAR(97) CHARACTER SET ascii COLLATE ascii_bin,
    CHECK ((owner = '@legacy' AND credential IS NULL)
        OR (owner <> '@legacy' AND credential IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS knowledge_point (
    id INT PRIMARY KEY CHECK (id > 0),
    name TEXT NOT NULL,
    subject VARCHAR(191) COLLATE utf8mb4_0900_bin NOT NULL,
    chapter VARCHAR(191) COLLATE utf8mb4_0900_bin NOT NULL,
    global_weight DOUBLE NOT NULL CHECK (global_weight BETWEEN 0 AND 1),
    INDEX ix_knowledge_subject_chapter (subject, chapter)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS bank_question (
    id INT PRIMARY KEY CHECK (id > 0),
    knowledge_id INT NOT NULL,
    type VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        CHECK (type IN ('CHOICE','FILL_BLANK','SUBJECTIVE_ITEM')),
    stem TEXT NOT NULL, answer TEXT NOT NULL, explanation TEXT,
    direct_knowledge BOOLEAN NOT NULL, active BOOLEAN NOT NULL,
    default_score DOUBLE NOT NULL CHECK (default_score > 0),
    options JSON NOT NULL CHECK (JSON_TYPE(options) = 'OBJECT'),
    FOREIGN KEY (knowledge_id) REFERENCES knowledge_point(id),
    INDEX ix_question_type_active (type, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS practice_settings (
    owner VARCHAR(32) COLLATE utf8mb4_bin PRIMARY KEY,
    choice_count INT NOT NULL CHECK (choice_count >= 0),
    fill_blank_count INT NOT NULL CHECK (fill_blank_count >= 0),
    subjective_count INT NOT NULL CHECK (subjective_count >= 0),
    review_percent INT NOT NULL CHECK (review_percent BETWEEN 0 AND 100),
    subjects JSON NOT NULL CHECK (JSON_TYPE(subjects) = 'ARRAY'),
    rotate BOOLEAN NOT NULL,
    CHECK (choice_count > 0 OR fill_blank_count > 0 OR subjective_count > 0),
    CHECK (NOT rotate OR JSON_LENGTH(subjects) > 0),
    FOREIGN KEY (owner) REFERENCES account(owner)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS paper (
    owner VARCHAR(32) COLLATE utf8mb4_bin NOT NULL,
    paper_id INT NOT NULL CHECK (paper_id > 0),
    PRIMARY KEY (owner, paper_id),
    FOREIGN KEY (owner) REFERENCES account(owner)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS paper_question (
    owner VARCHAR(32) COLLATE utf8mb4_bin NOT NULL,
    paper_id INT NOT NULL,
    question_number INT NOT NULL CHECK (question_number > 0),
    question_id INT NOT NULL CHECK (question_id > 0),
    knowledge_id INT NOT NULL CHECK (knowledge_id > 0),
    type VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
        CHECK (type IN ('CHOICE','FILL_BLANK','SUBJECTIVE_ITEM')),
    stem TEXT NOT NULL, answer TEXT NOT NULL, explanation TEXT,
    options JSON NOT NULL CHECK (JSON_TYPE(options) = 'OBJECT'),
    score DOUBLE NOT NULL CHECK (score > 0),
    PRIMARY KEY (owner, paper_id, question_number),
    UNIQUE (owner, paper_id, question_id),
    FOREIGN KEY (owner, paper_id) REFERENCES paper(owner, paper_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS grading_result (
    owner VARCHAR(32) COLLATE utf8mb4_bin NOT NULL,
    paper_id INT NOT NULL,
    objective_earned DOUBLE NOT NULL, objective_max DOUBLE NOT NULL,
    subjective_earned DOUBLE NOT NULL, subjective_max DOUBLE NOT NULL,
    submitted_at VARCHAR(40) CHARACTER SET ascii,
    CHECK (objective_earned BETWEEN 0 AND objective_max),
    CHECK (subjective_earned BETWEEN 0 AND subjective_max),
    PRIMARY KEY (owner, paper_id),
    FOREIGN KEY (owner, paper_id) REFERENCES paper(owner, paper_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS grading_score (
    owner VARCHAR(32) COLLATE utf8mb4_bin NOT NULL,
    paper_id INT NOT NULL,
    question_number INT NOT NULL,
    earned DOUBLE NOT NULL CHECK (earned >= 0),
    PRIMARY KEY (owner, paper_id, question_number),
    FOREIGN KEY (owner, paper_id) REFERENCES grading_result(owner, paper_id),
    FOREIGN KEY (owner, paper_id, question_number)
        REFERENCES paper_question(owner, paper_id, question_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
