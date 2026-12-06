-- 같은 사건 묶기 기준 하향 (#324): 관리자가 바꾸지 않은 행(이전 기본값)만 새 기본값으로, 바꾼 값은 유지
update system_config set config_value = '0.70' where config_key = 'STORY_AUTO_SAME_SUBJECT_SIMILARITY' and config_value in ('0.80', '0.8');
update system_config set config_value = '0.85' where config_key = 'STORY_AUTO_SIMILARITY' and config_value in ('0.92');
update system_config set config_value = '0.65' where config_key = 'STORY_CANDIDATE_SAME_SUBJECT_SIMILARITY' and config_value in ('0.70', '0.7');
