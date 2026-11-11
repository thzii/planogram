#!/usr/bin/env python3
"""Seed only the Docker development databases; preserve existing login passwords."""
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[2]
DATABASE = ROOT / 'backend/planogram-backend/database'


def sql(statement):
    result = subprocess.run([
        'docker', 'exec', '-i', 'retailvision-mariadb-canonical', 'sh', '-c',
        'exec mariadb -uroot -p"$MARIADB_ROOT_PASSWORD" --batch --skip-column-names retailvision_dev'
    ], input=statement, text=True, capture_output=True, check=True)
    return result.stdout.strip()


def main():
    if sql("SELECT COUNT(*) FROM user WHERE UserID='user-local-admin' AND Username='dev.admin' AND OrgID='org-local-dev'") != '1':
        raise SystemExit('Start the canonical local backend with its development admin seed first.')
    prerequisites = (DATABASE / 'seeds/001_demo_prerequisites.sql').read_text()
    demo = (DATABASE / 'seeds/002_diverse_demo_data.sql').read_text()
    # Keep prerequisite rows and the existing demo seed in one transaction.
    demo = demo.replace('START TRANSACTION;', '').replace('COMMIT;', '')
    print(sql('START TRANSACTION;\n' + prerequisites + demo + '\nCOMMIT;'))

    rows = sql("SELECT p.PlanogramID,s.OrgID FROM planogram p JOIN store s ON s.StoreID=p.StoreID WHERE p.PlanogramID IN ('planogram-seed-local','planogram-seed-alpha-hn','planogram-seed-alpha-hcm','planogram-seed-beta-dn','planogram-seed-beta-ct')")
    documents = []
    for row in rows.splitlines():
        planogram_id, org_id = row.split('\t')
        documents.append({'_id': 'config-' + planogram_id, 'OrgID': org_id,
                          'PlanogramID': planogram_id, 'Layout': {'rows': 2, 'columns': 2},
                          'CompetitorProducts': [], 'KPIRules': {}, 'TargetMetrics': {}})
    javascript = 'const docs=' + json.dumps(documents) + ';\n' + '''
for (const doc of docs) {
  db.PLANOGRAM_CONFIG.updateOne(
    {OrgID:doc.OrgID, PlanogramID:doc.PlanogramID},
    {$setOnInsert:doc}, {upsert:true});
}
print('Demo planogram layouts verified: ' + docs.length);
'''
    subprocess.run(['docker', 'exec', '-i', 'retailvision-mongodb-dev',
                    'mongosh', '--quiet', 'retailvision_dev', '--eval', javascript], check=True)
    print('Demo seed complete. New demo accounts use the existing dev.admin password.')


if __name__ == '__main__':
    main()
