-- Links ingredient names to Grocy products; tracked = false marks staples that are not kept in stock (salt, spices).
CREATE TABLE pantry_mapping (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ingredient_name  VARCHAR(200) NOT NULL,
    grocy_product_id BIGINT,
    tracked          BOOLEAN      NOT NULL,
    CONSTRAINT uk_pantry_mapping_name UNIQUE (ingredient_name)
);

-- Every "cooked" booking with the Grocy transactions it created, so it can be undone.
CREATE TABLE cooking_log (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipe_id       BIGINT        NOT NULL,
    servings        INT,
    cooked_at       TIMESTAMP(6)  NOT NULL,
    transaction_ids VARCHAR(4000) NOT NULL,
    undone          BOOLEAN       NOT NULL,
    CONSTRAINT fk_cooking_log_recipe FOREIGN KEY (recipe_id) REFERENCES recipe (id) ON DELETE CASCADE
);
CREATE INDEX ix_cooking_log_recipe ON cooking_log (recipe_id, cooked_at);
