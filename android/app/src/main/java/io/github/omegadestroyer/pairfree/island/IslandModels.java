// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

/** Stable slot numbers also key the user's local associations and photos. */
public final class IslandModels {
    public static final int ACTON = 3, GO = 4, PODS2 = 5, PODS3 = 6, CLIP = 7;
    public static final String[] BRAND = {"BOSE", "SONY", "SONY", "MARSHALL", "JBL", "APPLE", "APPLE", "HUAWEI"};
    public static final String[] NAME = {"QC Earbuds II", "WH-1000XM3", "WF-1000XM3", "Acton III",
            "Go 3", "AirPods 2", "AirPods 3", "FreeClip 2"};
    public static final int COUNT = NAME.length;
    static final String[] PHOTO = {"bose", "sonywh", "sonywf", "acton", "go3", "pods2", "pods3", "clip2"};
    static final String[] APP = {"Bose", "Sony | Sound Connect", "Sony | Sound Connect", "Marshall Bluetooth",
            null, null, null, "华为智慧音频"};
    static final String[] PACKAGE = {"com.bose.bosemusic", "com.sony.songpal.mdr", "com.sony.songpal.mdr",
            "com.zoundindustries.marshallbt", null, null, null, "com.huawei.smartaudio"};
    static final String[] PRODUCT = {
        "https://www.bose.com/pressroom/quietcomfort-earbuds-ii",
        "https://www.sony.jp/CorporateCruise/Press/201809/18-0905/",
        "https://www.sony.jp/CorporateCruise/Press/201907/19-0705/",
        "https://www.marshall.com/us/en/product/acton-iii?color=black&pid=1006008",
        "https://support.jbl.com/on/demandware.static/-/Sites-masterCatalog_Harman/default/dw0eb166bc/pdfs/JBL_Go3_SpecSheet_English.pdf",
        "https://support.apple.com/en-us/111856",
        "https://support.apple.com/en-us/111863",
        "https://consumer.huawei.com/cn/headphones/freeclip2/",
    };
    static final String[] DETAIL = {
        "按设备回复管理消噪模式、触控和三段音调。可切换均衡、人声、低音和明亮。ActiveSense、专属校准和固件更新请用 Bose。",
        "可切换专注降噪、交谈等手动场景。按耳机回复调节降噪、环境声、均衡器和降噪优化器。自动场景、语音包和固件更新请用 Sound Connect。",
        "查看双耳与充电盒电量，按耳机回复切换手动场景、环境声、触控和音效。自动场景、语音包和固件更新请用 Sound Connect。",
        "调节音量、低音和高音。可为音箱保存三组音色，切换音色不改变音量。摆位补偿和固件更新请用 Marshall Bluetooth。",
        "连接蓝牙音频后，可调手机媒体音量、播放、暂停和切歌。未确认 Go 3 支持 JBL 应用调音，不提供音箱均衡器或固件更新。",
        "普通第二代，耳机型号 A2031、A2032。若蓝牙只显示 AirPods，请手动关联。控制连接可用时按耳机回复显示电量等项目。也可在媒体页开盖估算电量，不能区分同型号耳机归属。轻点两下的设置和固件更新可用 Apple 设备完成。",
        "普通第三代，耳机型号 A2564、A2565。若蓝牙只显示 AirPods，请手动关联。控制连接可用时按耳机回复显示电量等项目。也可在媒体页开盖估算电量，不能区分同型号耳机归属。空间音频个性化和固件更新可用 Apple 设备完成。",
        "使用华为耳机通道，按设备回复显示电量、快捷音效、手势和佩戴检测等项目。固件升级和更多功能可用华为智慧音频。"
    };

    public static boolean isAirPods(int slot) { return slot == PODS2 || slot == PODS3; }

    /** A plain 'AirPods' or a duplicate-name suffix '(2)' says nothing about the generation. */
    public static int identify(String raw) {
        if (raw == null) return -1;
        String name = Normalizer.normalize(raw.trim(), Normalizer.Form.NFKC).toUpperCase(Locale.ROOT);
        String v = name.replaceAll("[^A-Z0-9]", "");
        if (v.startsWith("LE") || v.contains("ULTRA")) return -1;
        if (v.matches(".*(?:QUIETCOMFORT|QC)(?:EARBUDS|EB)(?:II|2)(?![IV0-9]).*")
                || v.matches(".*BOSE(?:QC|QUIETCOMFORT)(?:II|2)EARBUDS.*")
                || name.matches(".*消噪耳塞\\s*(?:II(?![IV0-9])|二代).*")) return 0;
        if (v.matches(".*WH1000XM3(?![0-9]).*")) return 1;
        if (v.matches(".*WF1000XM3(?![0-9]).*")) return 2;
        if (ActonProtocol.matches(name)) return ACTON;
        if (v.matches("JBLGO3(?:ECO)?")) return GO;
        if (v.matches("(?:HUAWEI)?FREECLIP2") && !name.contains("典藏")) return CLIP;
        if (!v.contains("AIRPODS") || v.contains("PRO") || v.contains("MAX")) return -1;
        if (name.matches(".*AIRPODS[ _-]*(?:2|\\(?第?\\s*[二2]\\s*代\\)?|\\(?2ND\\s*GEN(?:ERATION)?\\)?)")) return PODS2;
        if (name.matches(".*AIRPODS[ _-]*(?:3|\\(?第?\\s*[三3]\\s*代\\)?|\\(?3RD\\s*GEN(?:ERATION)?\\)?)")) return PODS3;
        return -1;
    }

    /** Prefer the advertised model. Only unrecognised audio devices may be manually linked. */
    public static int resolve(String name, String alias, String address, Map<String, ?> associations) {
        int slot = identify(name);
        if (slot >= 0) return slot;
        if (!canAssociate(name)) return -1;
        slot = identify(alias);
        // Acton writes require the audio device's own name to be verified by ActonProtocol.
        if (slot >= 0 && slot != ACTON) return slot;
        if (address != null) for (int i = 0; i < COUNT; i++) {
            if (i != ACTON && address.equals(associations.get("device" + i))) return i;
        }
        return -1;
    }

    /** Refuse known incompatible devices even when Android has a stale or misleading local alias. */
    static boolean canAssociate(String name) {
        if (name == null) return true;
        String s = Normalizer.normalize(name.trim(), Normalizer.Form.NFKC).toUpperCase(Locale.ROOT);
        if (s.matches("^(?:BLE|LE)[\\s_:-].*")) return false;
        if (s.matches(".*AIRPODS[ _-]*(PRO|MAX|[1456789]).*")) return false;
        if (s.matches(".*(?:FREECLIP\\s*2\\s*(?:S|典藏|COLLECTOR)|JBL[ _-]*GO[ _-]*[12456789]).*")) return false;
        return true;
    }
    private IslandModels() {}
}
