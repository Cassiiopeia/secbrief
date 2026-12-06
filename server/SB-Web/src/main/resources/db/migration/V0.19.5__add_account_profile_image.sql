-- 소셜 로그인 공급자가 준 프로필 사진 주소 (#309, 없으면 null, 계정 삭제 때 행과 함께 삭제)
alter table account add column profile_image_url varchar(800);
