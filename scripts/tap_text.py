import sys,subprocess,re
subprocess.run("adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1",shell=True)
s=open("/tmp/u.xml",encoding="utf-8").read()
for m in re.finditer(r'<node [^>]*?text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s):
    if m[1].strip()==sys.argv[1]:
        x,y=(int(m[2])+int(m[4]))//2,(int(m[3])+int(m[5]))//2; print("tap",sys.argv[1],x,y); subprocess.run(["adb","shell","input","tap",str(x),str(y)]); break
else: print("NOT FOUND",sys.argv[1])
