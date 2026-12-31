adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c; adb logcat -G 16M
adb shell am start -W -n io.github.lemonade1921.centcims/.MainActivity
for i in $(seq 60); do sleep 10; adb logcat -d -s BENCH:I | grep -q DONE && break; done
adb logcat -d -s BENCH:I | grep BENCH | sed 's/.*BENCH *: //' > bench.txt; cat bench.txt
adb exec-out screencap -p > shot.png
[ -s bench.txt ] || adb logcat -d -t 60 '*:E' > bench.txt
