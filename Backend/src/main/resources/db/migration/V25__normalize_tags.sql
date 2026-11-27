-- Free-form tags: every tag is stored once, lowercase (see TagNames.normalize), and writers may add
-- their own. Existing tags are rewritten in place so blog_tags keeps every link:
-- "Spring Boot" → "spring-boot", "CI/CD" → "ci-cd", "React" and "react" become one tag.

-- 1. The foreign key is re-created at the end (with ON UPDATE CASCADE)
ALTER TABLE blog_tags DROP CONSTRAINT IF EXISTS fk_blog_tags_tag;

-- 2. Old spelling → normalized spelling (same steps as TagNames.normalize, ASCII input)
CREATE TEMPORARY TABLE tag_map ON COMMIT DROP AS
SELECT tag AS old_tag,
       regexp_replace(
           regexp_replace(
               regexp_replace(
                   regexp_replace(lower(trim(tag)), '[\s_/]+', '-', 'g'),
                   '[^a-z0-9+#.-]', '', 'g'),
               '-{2,}', '-', 'g'),
           '^[-.]+|[-.]+$', '', 'g') AS new_tag,
       group_name
FROM tags;

-- 3. Links to a tag with nothing usable left are dropped
DELETE FROM blog_tags bt
USING tag_map m
WHERE bt.tag = m.old_tag AND m.new_tag = '';

-- 4. Re-point links to the new spelling; a blog tagged both "React" and "react" keeps one link
INSERT INTO blog_tags (blog_id, tag)
SELECT DISTINCT bt.blog_id, m.new_tag
FROM blog_tags bt
JOIN tag_map m ON m.old_tag = bt.tag
WHERE m.new_tag <> '' AND m.new_tag <> bt.tag
ON CONFLICT DO NOTHING;

DELETE FROM blog_tags bt
USING tag_map m
WHERE bt.tag = m.old_tag AND m.new_tag <> bt.tag;

-- Links whose tag row is missing would block the foreign key below
DELETE FROM blog_tags WHERE tag NOT IN (SELECT tag FROM tags) AND tag NOT IN (SELECT new_tag FROM tag_map);

-- 5. Tags: free tags have no group; created_at orders new tags
ALTER TABLE tags ALTER COLUMN group_name DROP NOT NULL;
ALTER TABLE tags ADD COLUMN IF NOT EXISTS created_at TIMESTAMP NOT NULL DEFAULT now();

-- one row per new spelling, keeping the group of the variant that was already normalized if any
INSERT INTO tags (tag, group_name)
SELECT DISTINCT ON (new_tag) new_tag, group_name
FROM tag_map
WHERE new_tag <> ''
ORDER BY new_tag, (old_tag = new_tag) DESC, group_name
ON CONFLICT (tag) DO NOTHING;

DELETE FROM tags t
USING tag_map m
WHERE t.tag = m.old_tag AND m.old_tag <> m.new_tag;

-- 6. Popular IT topics, so suggestions are useful from the first post
INSERT INTO tags (tag, group_name) VALUES
    ('kotlin', 'Language'), ('c#', 'Language'), ('php', 'Language'), ('ruby', 'Language'),
    ('dart', 'Language'), ('scala', 'Language'), ('bash', 'Language'),
    ('html', 'Frontend'), ('css', 'Frontend'), ('svelte', 'Frontend'), ('redux', 'Frontend'),
    ('vite', 'Frontend'), ('webassembly', 'Frontend'),
    ('spring', 'Backend'), ('express', 'Backend'), ('laravel', 'Backend'), ('dotnet', 'Backend'),
    ('graphql', 'Backend'), ('rest-api', 'Backend'), ('microservices', 'Backend'), ('websocket', 'Backend'),
    ('android', 'Mobile'), ('ios', 'Mobile'), ('flutter', 'Mobile'), ('react-native', 'Mobile'),
    ('linux', 'DevOps'), ('git', 'DevOps'), ('github-actions', 'DevOps'), ('terraform', 'DevOps'),
    ('nginx', 'DevOps'), ('azure', 'DevOps'), ('gcp', 'DevOps'),
    ('sqlite', 'Database'), ('elasticsearch', 'Database'), ('kafka', 'Database'),
    ('llm', 'AI & ML'), ('deep-learning', 'AI & ML'), ('nlp', 'AI & ML'), ('computer-vision', 'AI & ML'),
    ('prompt-engineering', 'AI & ML'), ('generative-ai', 'AI & ML'),
    ('system-design', 'Software Engineering'), ('clean-code', 'Software Engineering'),
    ('design-patterns', 'Software Engineering'), ('software-architecture', 'Software Engineering'),
    ('testing', 'Software Engineering'), ('tdd', 'Software Engineering'), ('performance', 'Software Engineering'),
    ('algorithms', 'Software Engineering'), ('beginners', 'Software Engineering'),
    ('interview', 'Career & Growth'), ('web-security', 'Technology')
ON CONFLICT (tag) DO NOTHING;

-- 7. Only normalized names from now on
ALTER TABLE tags ADD CONSTRAINT chk_tags_normalized
    CHECK (tag ~ '^[a-z0-9+#.]([a-z0-9+#.-]*[a-z0-9+#.])?$');

ALTER TABLE blog_tags
    ADD CONSTRAINT fk_blog_tags_tag
        FOREIGN KEY (tag) REFERENCES tags (tag) ON DELETE CASCADE ON UPDATE CASCADE;
