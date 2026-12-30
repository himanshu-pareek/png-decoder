# --- Setup Variables ---
# FX_VERSION = 25.0.4
# OS=linux
# ARCH=x64
FX_VERSION = 21.0.12
OS = osx
ARCH = aarch64
# Update these URLs for your specific OS/Architecture from https://gluonhq.com/products/javafx/
SDK_URL = https://download2.gluonhq.com/openjfx/$(FX_VERSION)/openjfx-$(FX_VERSION)_$(OS)-$(ARCH)_bin-sdk.zip
JMODS_URL = https://download2.gluonhq.com/openjfx/$(FX_VERSION)/openjfx-$(FX_VERSION)_$(OS)-$(ARCH)_bin-jmods.zip

# --- Build Variables ---
JAVAFX_SDK = libs/javafx-sdk/lib
JAVAFX_JMODS = libs/javafx-jmods
MODULES = javafx.controls,jdk.httpserver,java.net.http,java.desktop
APP_MAIN_CLASS = Demo
APP_SRC = Demo.java
OUT_DIR = out
DIST_DIR = dist
APP_NAME = Demo

# Default target
all: compile

setup-app:
	@echo "Creating libs directory..."
	@mkdir -p libs
	@echo "Downloading JavaFX $(FX_VERSION) SDK..."
	curl -L $(SDK_URL) -o libs/sdk.zip
	@echo "Downloading JavaFX $(FX_VERSION) JMODs..."
	curl -L $(JMODS_URL) -o libs/jmods.zip
	@echo "Extracting files..."
	unzip -q libs/sdk.zip -d libs/
	unzip -q libs/jmods.zip -d libs/
	@echo "Formatting directory names..."
	@rm -rf libs/javafx-sdk libs/javafx-jmods
	mv libs/javafx-sdk-$(FX_VERSION) libs/javafx-sdk
	mv libs/javafx-jmods-$(FX_VERSION) libs/javafx-jmods
	@echo "Cleaning up zip files..."
	rm libs/sdk.zip libs/jmods.zip
	@echo "Setup complete! SDK and JMODs are ready in the libs/ directory."

compile-app:
	@mkdir -p $(OUT_DIR)
	javac -d $(OUT_DIR) --module-path $(JAVAFX_SDK) --add-modules $(MODULES) -cp $(OUT_DIR) $(APP_SRC)

run-app: compile-app
	java --module-path $(JAVAFX_SDK) --add-modules $(MODULES) -cp $(OUT_DIR) $(APP_MAIN_CLASS)

jar-app: compile-app
	jar cfe $(OUT_DIR)/$(APP_MAIN_CLASS).jar $(APP_MAIN_CLASS) -C $(OUT_DIR) .

dist-app: jar-app
	@echo "Creating native distribution in $(DIST_DIR)..."
	@mkdir -p $(DIST_DIR)
	jpackage \
	  --type app-image \
	  --name $(APP_NAME) \
	  --input $(OUT_DIR) \
	  --main-jar $(APP_MAIN_CLASS).jar \
	  --main-class $(APP_MAIN_CLASS) \
	  --module-path $(JAVAFX_JMODS) \
	  --add-modules $(MODULES) \
	  --dest $(DIST_DIR)
	@echo "Done! Check the $(DIST_DIR) directory."

clean:
	rm -rf $(OUT_DIR) $(DIST_DIR)

png-viewer: out/PNGViewer.class
	java --module-path $(JAVAFX_SDK) --add-modules $(MODULES) -cp $(OUT_DIR) PNGViewer $(ARGS)

png-decoder: out/PNGDecoder.class
	java -cp $(OUT_DIR) PNGDecoder $(ARGS)

out/PNGViewer.class: out/PNGDecoder.class out/PixelData.class out/Util.class PNGViewer.java
	@mkdir -p $(OUT_DIR)
	javac -d $(OUT_DIR) --module-path $(JAVAFX_SDK) --add-modules $(MODULES) -cp $(OUT_DIR) PNGViewer.java

out/PNGDecoder.class: PNGDecoder.java out/ImageHeader.class out/PixelData.class out/PNGImageHeader.class out/Util.class
	javac -d $(OUT_DIR) -cp $(OUT_DIR) PNGDecoder.java

out/PNGImageHeader.class: PNGImageHeader.java out/ImageHeader.class
	javac -d $(OUT_DIR) PNGImageHeader.java

out/ImageHeader.class: ImageHeader.java out/Util.class
	javac -d $(OUT_DIR) ImageHeader.java

out/PixelData.class: PixelData.java
	javac -d $(OUT_DIR) PixelData.java

png2img: out/PNG2IMG.class
	java -cp $(OUT_DIR) PNG2IMG $(ARGS)

out/PNG2IMG.class: PNG2IMG.java out/PNGDecoder.class out/ImageHeader.class out/PixelData.class out/Util.class
	javac -d $(OUT_DIR) PNG2IMG.java

out/Util.class: Util.java
	javac -d $(OUT_DIR) Util.java

img2png: out/IMG2PNG.class
	java -cp $(OUT_DIR) IMG2PNG $(ARGS)

out/IMG2PNG.class: IMG2PNG.java out/PNGEncoder.class out/Util.class out/RefImage.class out/PNGImage.class
	javac -d $(OUT_DIR) IMG2PNG.java

out/PNGEncoder.class: PNGEncoder.java out/RefImage.class
	javac -d $(OUT_DIR) PNGEncoder.java

out/RefImage.class: RefImage.java out/Util.class out/ImageHeader.class
	javac -d $(OUT_DIR) RefImage.java

