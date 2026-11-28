CREATE TABLE category (
    id   BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT uk_category_name UNIQUE (name)
);

CREATE TABLE recipe (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title          VARCHAR(200)  NOT NULL,
    description    VARCHAR(4000),
    servings       INT,
    kcal           INT,
    protein_grams  DECIMAL(6, 1),
    carbs_grams    DECIMAL(6, 1),
    fat_grams      DECIMAL(6, 1),
    kind           VARCHAR(20)   NOT NULL,
    base_recipe_id BIGINT,
    source_type    VARCHAR(20)   NOT NULL,
    source_ref     VARCHAR(1000),
    created_at     TIMESTAMP(6)  NOT NULL,
    updated_at     TIMESTAMP(6)  NOT NULL,
    CONSTRAINT fk_recipe_base FOREIGN KEY (base_recipe_id) REFERENCES recipe (id) ON DELETE SET NULL
);
CREATE INDEX ix_recipe_kind_title ON recipe (kind, title);

CREATE TABLE recipe_category (
    recipe_id   BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    PRIMARY KEY (recipe_id, category_id),
    CONSTRAINT fk_recipe_category_recipe FOREIGN KEY (recipe_id) REFERENCES recipe (id) ON DELETE CASCADE,
    CONSTRAINT fk_recipe_category_category FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE CASCADE
);

CREATE TABLE ingredient (
    id        BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipe_id BIGINT         NOT NULL,
    position  INT            NOT NULL,
    quantity  DECIMAL(10, 3),
    unit      VARCHAR(30),
    name      VARCHAR(200)   NOT NULL,
    note      VARCHAR(300),
    CONSTRAINT fk_ingredient_recipe FOREIGN KEY (recipe_id) REFERENCES recipe (id) ON DELETE CASCADE
);

CREATE TABLE step (
    id               BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipe_id        BIGINT NOT NULL,
    position         INT    NOT NULL,
    text             VARCHAR(2000) NOT NULL,
    duration_minutes INT,
    CONSTRAINT fk_step_recipe FOREIGN KEY (recipe_id) REFERENCES recipe (id) ON DELETE CASCADE
);

-- Ingredients are referenced by their position within the recipe, because
-- ingredients and steps are always synchronised position by position.
CREATE TABLE step_ingredient (
    step_id             BIGINT NOT NULL,
    ingredient_position INT    NOT NULL,
    PRIMARY KEY (step_id, ingredient_position),
    CONSTRAINT fk_step_ingredient_step FOREIGN KEY (step_id) REFERENCES step (id) ON DELETE CASCADE
);

CREATE TABLE meal_plan (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    week_start DATE        NOT NULL,
    week_end   DATE        NOT NULL,
    version    VARCHAR(30),
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_meal_plan_week_start UNIQUE (week_start)
);

CREATE TABLE meal_plan_entry (
    id                   BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    meal_plan_id         BIGINT      NOT NULL,
    entry_date           DATE        NOT NULL,
    slot                 VARCHAR(20) NOT NULL,
    servings             INT,
    recipe_id            BIGINT      NOT NULL,
    leftover             BOOLEAN     NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_meal_plan_entry_slot UNIQUE (meal_plan_id, entry_date, slot),
    CONSTRAINT fk_meal_plan_entry_plan FOREIGN KEY (meal_plan_id) REFERENCES meal_plan (id) ON DELETE CASCADE,
    CONSTRAINT fk_meal_plan_entry_recipe FOREIGN KEY (recipe_id) REFERENCES recipe (id) ON DELETE CASCADE
);

CREATE TABLE step_note (
    id                 BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipe_id          BIGINT       NOT NULL,
    step_id            BIGINT,
    step_text_snapshot VARCHAR(2000) NOT NULL,
    text               VARCHAR(4000) NOT NULL,
    input_method       VARCHAR(10)  NOT NULL,
    created_at         TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_step_note_recipe FOREIGN KEY (recipe_id) REFERENCES recipe (id) ON DELETE CASCADE,
    CONSTRAINT fk_step_note_step FOREIGN KEY (step_id) REFERENCES step (id) ON DELETE SET NULL
);
CREATE INDEX ix_step_note_recipe ON step_note (recipe_id, created_at);
