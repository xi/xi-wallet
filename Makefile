build/outputs/apk/release/xi-wallet-release.apk: $(shell find src/ -type f) src/main/res/drawable/ .keystore
	./gradlew assembleRelease

.keystore:
	keytool -genkey -keystore .keystore -keyalg RSA -keysize 2048 -validity 10000 -alias app -dname "cn=Unknown, ou=Unknown, o=Unknown, c=Unknown" -storepass CHANGEME -keypass CHANGEME

.PHONY: install
install:
	adb install build/outputs/apk/release/xi-wallet-release.apk

src/main/res/drawable/:
	mkdir $@
	./fetch_icons.sh
	python3 ic_launcher_foreground.py > $@/ic_launcher_foreground.xml

.PHONY: clean
clean:
	rm -rf build/ src/main/res/drawable/
