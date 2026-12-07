import unittest
from collect import eligible,A32_FILES
class Test(unittest.TestCase):
 def test_valid(self):
  for p in A32_FILES: self.assertTrue(eligible('/vendor/'+p),p)
  self.assertTrue(eligible('/odm/etc/camera/tuning.xml'))
 def test_invalid(self):
  for p in ('/data/camera/photo.jpg','/sdcard/camera/test.bin','/vendor/../data/camera.so','/vendor/lib64/libwifi.so','/vendor/etc/camera;id.so','/vendor/etc/camera/secret.jpg'): self.assertFalse(eligible(p),p)
if __name__=='__main__': unittest.main()
