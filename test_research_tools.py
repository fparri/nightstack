#!/usr/bin/env python3
import json,sqlite3,sys,tempfile,unittest,zipfile
from pathlib import Path
from compare_benchmarks import compare
sys.path.insert(0,str(Path(__file__).parent/'apk-research'))
from compare_indexes import compare as diff
class Tests(unittest.TestCase):
    def test_reports(self):
        with tempfile.TemporaryDirectory() as d:
            paths=[Path(d)/f'{i}.zip' for i in range(2)]
            for i,p in enumerate(paths):
                with zipfile.ZipFile(p,'w') as z:
                    z.writestr('report.json',json.dumps({'sharp':i,'camera2Frames':[{'iso':100},{'iso':300}], 'processingSeconds':i+1}))
                    z.writestr('04_finale.jpg',b'same')
            x=compare(paths);self.assertEqual(x['differentSettings']['sharp'],[0,1]);self.assertEqual(x['reports'][0]['iso']['median'],200);self.assertEqual(x['reports'][0]['imageHashes'],x['reports'][1]['imageHashes'])
    def test_indexes(self):
        with tempfile.TemporaryDirectory() as d:
            paths=[Path(d)/f'{i}.db' for i in range(2)]
            for i,p in enumerate(paths):
                with sqlite3.connect(p) as c:
                    c.execute('create table refs(kind text,target text)');c.executemany('insert into refs values (?,?)',[('call','OIS'),('field',f'OIS{i}'),('call','ignored')])
            x=diff(*paths,'ois');self.assertEqual(x['onlyA'],['field: OIS0']);self.assertEqual(x['onlyB'],['field: OIS1']);self.assertEqual(x['common'],{'call: OIS':[1,1]})
if __name__=='__main__':unittest.main()
