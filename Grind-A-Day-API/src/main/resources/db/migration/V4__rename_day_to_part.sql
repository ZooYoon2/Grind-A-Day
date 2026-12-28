-- V4: 단어 묶음 이름을 Day 에서 Part 로. 하루에 하나씩 끝내는 단위가 아니라 단어 30개 묶음이라서 (D-013)
-- 번호, 주제(topics), id, 단어 순서는 그대로라 학습 기록(t_user_progress 등)에 영향이 없다

ALTER TABLE t_collections RENAME COLUMN day_number TO part_number;

UPDATE t_collections
   SET type  = 'part',
       title = 'Part ' || part_number
 WHERE type = 'day_pack';
