-- Milestone 4: tasks.
CREATE TABLE tasks (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id    BIGINT       NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    title         VARCHAR(200) NOT NULL,
    description   TEXT,
    status        VARCHAR(20)  NOT NULL DEFAULT 'TODO',
    priority      VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    -- Sorting by the text 'priority' would give CRITICAL, HIGH, LOW, MEDIUM.
    -- This read-only column gives the real order and is what "sort=priority" uses.
    priority_rank SMALLINT     GENERATED ALWAYS AS (
                      CASE priority WHEN 'LOW' THEN 1 WHEN 'MEDIUM' THEN 2 WHEN 'HIGH' THEN 3 ELSE 4 END
                  ) STORED,
    due_date      DATE,
    assignee_id   BIGINT       REFERENCES users (id),
    reporter_id   BIGINT       NOT NULL REFERENCES users (id),
    completed_at  TIMESTAMPTZ,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_tasks_status CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE')),
    CONSTRAINT ck_tasks_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
);

CREATE INDEX idx_tasks_project_status ON tasks (project_id, status);  -- board and project list
CREATE INDEX idx_tasks_assignee ON tasks (assignee_id);               -- "my tasks"
CREATE INDEX idx_tasks_due_date ON tasks (due_date);                  -- overdue and due-date filters
