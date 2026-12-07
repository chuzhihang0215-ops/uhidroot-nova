# CVE-2026-99491 - Android TOOL / KernelSU build
# Usage: make [target] [NDK=/path] [API=24] [ARCH=arm64]
#        make run [MODE=real_cred|tracefs|no-tracefs] [KSU=0|1] [CACHE=0|1]
#
# Modes:
#   real_cred    [verified]      forged-cred + inline KSU (verified target full success)
#   tracefs      [non-mainline]  legacy tracefs direct-cred (maintained; 2026-11-22 rework 5/5)
#   no-tracefs   [non-mainline]  real_cred fork, swap + fork/exec KSU (maintained; 5/5 block)

NDK        ?= /opt/android-ndk-r29
API        ?= 24
ARCH       ?= arm64
BUILD      ?= build
SRC        ?= src
DATA       ?= data
DEVICE_DIR ?= /data/local/tmp/cve99491
ADB        ?= adb
MODE       ?= real_cred
KSU        ?= 0
CACHE      ?= 0

ALLOWED_MODES := real_cred tracefs no-tracefs
ifeq ($(filter $(MODE),$(ALLOWED_MODES)),)
$(error MODE must be one of: $(ALLOWED_MODES))
endif
ifneq ($(filter 0 1,$(KSU)),$(KSU))
$(error KSU must be 0 or 1)
endif
ifneq ($(filter 0 1,$(CACHE)),$(CACHE))
$(error CACHE must be 0 or 1)
endif

# Exact release of the supported target (Android 17, 6.12.58 GKI).
KSU_RELEASE ?= 6.12.58-android16-6-g142ddad31e60-abogki576095858-4k
PROFILE     ?= $(DATA)/profile.json
RELEASE_DIR ?= $(HOME)/.local/share/android-cve-env/kernels/honor-ylp-w00/$(KSU_RELEASE)

NDK_BIN := $(NDK)/toolchains/llvm/prebuilt/linux-x86_64/bin

ifeq ($(ARCH),arm64)
TRIPLE := aarch64-linux-android$(API)
else ifeq ($(ARCH),arm)
TRIPLE := armv7a-linux-androideabi$(API)
else
$(error ARCH must be "arm64" or "arm")
endif

CC       := $(NDK_BIN)/$(TRIPLE)-clang
CFLAGS   ?= -O2 -Wall -Wextra -Wno-unused-parameter -fPIE -fstack-protector-strong
# 产物里不许出现构建机路径：__FILE__ 与调试信息都会带绝对路径，
# 现场曾因此在 assets/tool 里泄漏 /home/lucky/...（release-process §2 禁止）。
# DEBUG=1 时保留调试信息，只做路径重写。
ifeq ($(DEBUG),1)
CFLAGS   += -g
endif
CFLAGS   += -ffile-prefix-map=$(CURDIR)=. -fmacro-prefix-map=$(CURDIR)=.
CPPFLAGS ?=
LDFLAGS  ?= -pie
LDLIBS   ?=

PROBE_SRC := $(SRC)/probe.c
TOOL_SRC := $(SRC)/tool.c
KSU_SRC := $(SRC)/ko_patch.c
KSU_BOOT_SRC := $(SRC)/ksu_boot.c
KSU_SYMS := $(DATA)/ko_syms_$(KSU_RELEASE).txt
SRC_HDRS := $(wildcard $(SRC)/*.h)
PROBE     := $(BUILD)/probe
TOOL     := $(BUILD)/tool
TOOL_OBJ := $(BUILD)/tool.o
KSU_OBJ := $(BUILD)/ko_patch.o
KSU_BOOT_OBJ := $(BUILD)/ksu_boot.o

.DELETE_ON_ERROR:
.PHONY: all probe tool leakgen build-all profile profile-check push run logs clean help

all: tool

$(BUILD):
	@mkdir -p $@

$(PROBE): $(PROBE_SRC) $(SRC_HDRS) | $(BUILD)
	$(CC) $(CPPFLAGS) $(CFLAGS) $(LDFLAGS) -o $@ $< $(LDLIBS)

probe: $(PROBE)

tool:
	@if [ ! -f "$(TOOL_SRC)" ]; then \
		echo "[-] $(TOOL_SRC) not found"; \
		exit 1; \
	fi
	@$(MAKE) --no-print-directory $(TOOL)

$(TOOL_OBJ): $(TOOL_SRC) $(SRC_HDRS) | $(BUILD)
	$(CC) $(CPPFLAGS) $(CFLAGS) -c -o $@ $<

$(KSU_OBJ): $(KSU_SRC) $(SRC_HDRS) | $(BUILD)
	$(CC) $(CPPFLAGS) $(CFLAGS) -c -o $@ $<

$(KSU_BOOT_OBJ): $(KSU_BOOT_SRC) $(SRC_HDRS) | $(BUILD)
	$(CC) $(CPPFLAGS) $(CFLAGS) -c -o $@ $<

$(TOOL): $(TOOL_OBJ) $(KSU_OBJ) $(KSU_BOOT_OBJ)
	$(CC) $(LDFLAGS) -o $@ $^ $(LDLIBS)

# CVE-2026-98499 OOB-read harness used during the analysis (optional).
LEAKGEN_SRC := scripts/leak/leakgen.c
LEAKGEN     := $(BUILD)/leakgen

$(LEAKGEN): $(LEAKGEN_SRC) | $(BUILD)
	$(CC) $(CPPFLAGS) $(CFLAGS) $(LDFLAGS) -o $@ $< $(LDLIBS)

leakgen: $(LEAKGEN)

build-all: probe tool leakgen

# Regenerate the flat JSON profile (source of truth) from a release dir.
profile:
	python3 -I scripts/adapt.py --release-dir "$(RELEASE_DIR)" \
		--require-release "$(KSU_RELEASE)" --profile "$(PROFILE)"
	python3 -I scripts/adapt.py --validate "$(PROFILE)" \
		--require-release "$(KSU_RELEASE)"

profile-check:
	python3 -I scripts/adapt.py --validate "$(PROFILE)" \
		--require-release "$(KSU_RELEASE)"

push: tool profile-check
	@if [ ! -f "$(KSU_SYMS)" ]; then \
		echo "[-] missing $(KSU_SYMS) (KSU_RELEASE=$(KSU_RELEASE))" >&2; \
		exit 1; \
	fi
	@rel=$$(sed -n 's/^# kernel_release: //p' "$(KSU_SYMS)"); \
	if [ "$$rel" != "$(KSU_RELEASE)" ]; then \
		echo "[-] $(KSU_SYMS) header release '$$rel' != KSU_RELEASE '$(KSU_RELEASE)'" >&2; \
		exit 1; \
	fi
	@echo "[*] ko-syms: $(KSU_RELEASE)"
	$(ADB) shell mkdir -p $(DEVICE_DIR)
	$(ADB) push $(TOOL) $(DEVICE_DIR)/tool.new
	$(ADB) shell "chmod 755 $(DEVICE_DIR)/tool.new && mv -f $(DEVICE_DIR)/tool.new $(DEVICE_DIR)/tool"
	$(ADB) push $(PROFILE) $(DEVICE_DIR)/profile.json.new
	$(ADB) shell "chmod 644 $(DEVICE_DIR)/profile.json.new && mv -f $(DEVICE_DIR)/profile.json.new $(DEVICE_DIR)/profile.json"
	$(ADB) push $(KSU_SYMS) $(DEVICE_DIR)/ko-syms-$(KSU_RELEASE).txt.new
	$(ADB) shell "mv -f $(DEVICE_DIR)/ko-syms-$(KSU_RELEASE).txt.new $(DEVICE_DIR)/ko-syms-$(KSU_RELEASE).txt"

run: push
	@flags="--mode=$(MODE) --profile $(DEVICE_DIR)/profile.json --workdir $(DEVICE_DIR)"; \
	if [ "$(CACHE)" = 1 ]; then \
		flags="$$flags --cache"; \
		echo "[!] cache is extraction-only; KSU is ignored"; \
	elif [ "$(KSU)" = 1 ]; then \
		flags="$$flags --ksu --syms $(DEVICE_DIR)/ko-syms-$(KSU_RELEASE).txt"; \
	fi; \
	echo "[!] running $$flags on the device (destructive)"; \
	$(ADB) shell "cd $(DEVICE_DIR) && ./tool $$flags"

logs:
	@mkdir -p logs
	$(ADB) logcat -d -b all -v threadtime > logs/logcat-$$(date +%Y%m%d-%H%M%S).log
	-$(ADB) shell dmesg > logs/dmesg-$$(date +%Y%m%d-%H%M%S).log

clean:
	rm -rf $(BUILD)

help:
	@echo "Usage: make [target] [NDK=...] [API=...] [ARCH=...]"
	@echo "Targets:"
	@echo "  all/tool   build the TOOL (default; $(ARCH), API $(API))"
	@echo "  probe       build the standalone probe"
	@echo "  leakgen   build the CVE-2026-98499 leak harness (optional)"
	@echo "  build-all build probe, tool and leakgen"
	@echo "  profile   generate/validate $(PROFILE) from RELEASE_DIR"
	@echo "  profile-check  validate $(PROFILE)"
	@echo "  push      push tool, profile.json and the ko-syms table"
	@echo "  run       push and execute tool with MODE/KSU/CACHE and --profile (destructive)"
	@echo "  logs      dump logcat and dmesg into logs/"
	@echo "  clean     remove $(BUILD)/"
	@echo "Variables:"
	@echo "  DEVICE_DIR=$(DEVICE_DIR)  ADB=$(ADB)"
	@echo "  KSU_RELEASE=$(KSU_RELEASE)"
	@echo "  PROFILE=$(PROFILE)"
	@echo "  RELEASE_DIR=$(RELEASE_DIR)"
	@echo "Modes (MODE=, default real_cred):"
	@echo "  real_cred    [verified]      forged-cred + inline KSU (verified target full success)"
	@echo "  tracefs      [non-mainline]  legacy tracefs direct-cred (maintained; 2026-11-22 rework 5/5)"
	@echo "  no-tracefs   [non-mainline]  real_cred fork, swap + fork/exec KSU (maintained; 5/5 block)"
	@echo "  KSU=0|1 (add --ksu)  CACHE=0|1 (extraction only)"
