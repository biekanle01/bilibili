-- 将有效视频与封面地址迁移到本地 MinIO 公开只读直链
-- 封面对象键不带扩展名，由 Content-Type 决定浏览器展示方式
UPDATE video
SET video_url = CONCAT('http://localhost:9000/bilibili-media/videos/', id, '.mp4'),
    cover_url = CONCAT('http://localhost:9000/bilibili-media/covers/', id)
WHERE is_deleted = 0
  AND (video_url LIKE '%storage.googleapis.com%'
    OR cover_url LIKE '%picsum.photos%');
