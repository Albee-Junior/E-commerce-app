#!/bin/sh
set -eu
STAMP=$(date +%Y%m%d_%H%M%S)
pg_dump -h postgres -U verve verve | gzip > "/backups/verve_${STAMP}.sql.gz"
find /backups -name "verve_*.sql.gz" -mtime +14 -delete
echo "Backup complete: /backups/verve_${STAMP}.sql.gz"
