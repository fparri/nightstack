import unittest
from dex import decode, cfg, signed, uleb

def decode_all(words):
    out=[];p=0
    while p<len(words):
        x=decode(words,p,['tag'],['LTest;'],['LTest;->x:I'],['LTest;->call()V'],['()V']);out.append(x);p+=x.size
    return out
class TestDex(unittest.TestCase):
    def test_signed(self):
        self.assertEqual(signed(15,4),-1);self.assertEqual(uleb(bytes([0x7f]),0,True),(-1,1))
    def test_move_const(self):
        a=decode_all([0xf312,0x2101,0x0113,0xfffd,0x000e]);self.assertEqual(a[0].regs,(3,));self.assertEqual(a[0].literal,-1);self.assertEqual(a[1].regs,(1,2));self.assertEqual(a[2].literal,-3)
    def test_call(self):
        a=decode_all([0x306e,0,0x0321,0x000e]);self.assertEqual(a[0].regs,(1,2,3));self.assertEqual(a[0].kind,'call');self.assertEqual(a[0].ref,'LTest;->call()V')
    def test_if(self):
        a=decode_all([0x0038,3,0x000e,0x000e]);b,e=cfg(a);self.assertEqual(set(b),{0,2,3});self.assertEqual(set(e),{(0,2,'false'),(0,3,'true')})
    def test_switch(self):
        a=decode_all([0x002b,6,0,0x000e,0x000e,0x000e,0x0100,2,10,0,4,0,5,0]);b,e=cfg(a);self.assertEqual(set(e),{(0,3,'default'),(0,4,'10'),(0,5,'11')})
    def test_catch(self):
        a=decode_all([0x0000,0x000e,0x000d,0x000e]);b,e=cfg(a,[(0,1,[('LEx;',2)])]);self.assertIn((0,2,'catch LEx;'),e)
    def test_unknown(self):
        with self.assertRaises(KeyError):decode_all([0x003e])
    def test_bad_target(self):
        with self.assertRaises(ValueError):cfg(decode_all([0x7f28]))
if __name__=='__main__':unittest.main()
