package com.incarcloud.rooster.demo.service;

import com.incarcloud.rooster.datapack.CommandFactoryJTT808;
import com.incarcloud.rooster.demo.dto.CommandResult;
import com.incarcloud.rooster.demo.dto.FieldSegment;
import com.incarcloud.rooster.demo.dto.ParseResult;
import com.incarcloud.rooster.gather.cmd.CommandFactory;
import com.incarcloud.rooster.gather.cmd.CommandType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.util.ReferenceCountUtil;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 演示用服务：
 *   1. 解析 0x0200 位置上报报文，输出字段切片用于前端高亮
 *   2. 构造 0x8201 位置查询指令
 *
 * 为了让前端能精确把每一个字节映射到协议字段，本服务自己按 JT/T 808
 * 协议规范计算偏移量，不依赖底层解析器的内部状态。
 */
@Service
public class JTT808DemoService {

    private static final CommandFactory commandFactory = new CommandFactoryJTT808();

    // ============================================================
    //  上行：解析 0x0200 位置信息汇报
    // ============================================================
    public ParseResult parsePositionUpload(String hexInput) {
        if (hexInput == null) {
            return ParseResult.fail("输入为空");
        }
        String cleaned = hexInput.replaceAll("\\s+", "").toUpperCase();
        if (cleaned.isEmpty()) {
            return ParseResult.fail("输入为空");
        }
        if (cleaned.length() % 2 != 0) {
            return ParseResult.fail("hex 字符长度必须为偶数");
        }
        if (!cleaned.matches("[0-9A-F]+")) {
            return ParseResult.fail("hex 仅允许 0-9 和 A-F 字符");
        }

        byte[] raw;
        try {
            raw = hexToBytes(cleaned);
        } catch (Exception e) {
            return ParseResult.fail("hex 解析失败: " + e.getMessage());
        }

        if (raw.length < 15) {
            return ParseResult.fail("报文长度过短，至少需要 15 字节");
        }
        if ((raw[0] & 0xFF) != 0x7E || (raw[raw.length - 1] & 0xFF) != 0x7E) {
            return ParseResult.fail("报文必须以 0x7E 开始和结束");
        }

        // 反转义：去掉首尾 0x7E，再做 0x7D 0x02→0x7E、0x7D 0x01→0x7D 替换
        byte[] inner = new byte[raw.length - 2];
        System.arraycopy(raw, 1, inner, 0, raw.length - 2);
        byte[] unescapedInner = unescape(inner);
        byte[] unescaped = new byte[unescapedInner.length + 2];
        unescaped[0] = 0x7E;
        System.arraycopy(unescapedInner, 0, unescaped, 1, unescapedInner.length);
        unescaped[unescaped.length - 1] = 0x7E;

        if (unescaped.length < 15) {
            return ParseResult.fail("反转义后报文长度过短");
        }

        // 校验消息 ID 必须是 0x0200
        int msgId = ((unescaped[1] & 0xFF) << 8) | (unescaped[2] & 0xFF);
        if (msgId != 0x0200) {
            return ParseResult.fail(String.format(
                "本演示仅支持 0x0200（位置信息汇报），当前消息 ID 为 0x%04X", msgId));
        }

        ParseResult result = new ParseResult();
        result.setSuccess(true);
        result.setMessage("解析成功");
        result.setOriginalHex(cleaned);
        result.setUnescapedHex(bytesToHex(unescaped));

        List<FieldSegment> fields = new ArrayList<>();
        Map<String, Object> summary = new LinkedHashMap<>();

        // ---- 帧头/消息头 ----
        fields.add(new FieldSegment("帧头", 0, 1, hex(unescaped, 0, 1),
            "0x7E", "JT/T 808 报文起始定界符", "header"));

        fields.add(new FieldSegment("消息 ID", 1, 2, hex(unescaped, 1, 2),
            "0x0200 (位置信息汇报)", "标识该报文为终端上报位置信息", "header"));

        int bodyProps = ((unescaped[3] & 0xFF) << 8) | (unescaped[4] & 0xFF);
        int bodyLen = bodyProps & 0x03FF;
        fields.add(new FieldSegment("消息体属性", 3, 2, hex(unescaped, 3, 2),
            String.format("消息体长度=%d 字节，加密方式=%d", bodyLen, (bodyProps >> 10) & 0x07),
            "高 6 位为加密、分包、保留标志；低 10 位为消息体长度", "header"));

        String phone = bcdToString(unescaped, 5, 6);
        fields.add(new FieldSegment("终端手机号", 5, 6, hex(unescaped, 5, 6),
            phone, "BCD 编码的设备 SIM 卡号（12 位数字）", "header"));

        int msgSeq = ((unescaped[11] & 0xFF) << 8) | (unescaped[12] & 0xFF);
        fields.add(new FieldSegment("消息流水号", 11, 2, hex(unescaped, 11, 2),
            String.valueOf(msgSeq), "终端递增的消息序号，用于平台应答匹配", "header"));

        summary.put("终端 ID", phone);
        summary.put("消息流水号", msgSeq);

        // ---- 消息体（0x0200 位置） ----
        int bodyStart = 13;
        if (unescaped.length < bodyStart + 28 + 2) {
            return ParseResult.fail("0x0200 报文体不完整，至少需要 28 字节");
        }

        long alarm = readUInt32(unescaped, bodyStart);
        fields.add(new FieldSegment("报警标志", bodyStart, 4, hex(unescaped, bodyStart, 4),
            alarmDesc(alarm), "32 位标志位，每一位代表一种报警（超速、疲劳驾驶等）", "body"));

        long status = readUInt32(unescaped, bodyStart + 4);
        fields.add(new FieldSegment("状态", bodyStart + 4, 4, hex(unescaped, bodyStart + 4, 4),
            statusDesc(status), "32 位标志位，ACC 状态、定位状态、经纬度南北/东西、行驶状态等", "body"));

        long latRaw = readUInt32(unescaped, bodyStart + 8);
        double latitude = latRaw / 1_000_000.0;
        if ((status & 0x04) != 0) latitude = -latitude; // 南纬
        fields.add(new FieldSegment("纬度", bodyStart + 8, 4, hex(unescaped, bodyStart + 8, 4),
            String.format("%.6f°", latitude), "DWORD，单位 1/1,000,000 度", "body"));

        long lngRaw = readUInt32(unescaped, bodyStart + 12);
        double longitude = lngRaw / 1_000_000.0;
        if ((status & 0x08) != 0) longitude = -longitude; // 西经
        fields.add(new FieldSegment("经度", bodyStart + 12, 4, hex(unescaped, bodyStart + 12, 4),
            String.format("%.6f°", longitude), "DWORD，单位 1/1,000,000 度", "body"));

        int altitude = readUInt16(unescaped, bodyStart + 16);
        fields.add(new FieldSegment("高程", bodyStart + 16, 2, hex(unescaped, bodyStart + 16, 2),
            altitude + " m", "海拔高度，单位米", "body"));

        int speedRaw = readUInt16(unescaped, bodyStart + 18);
        double speed = speedRaw / 10.0;
        fields.add(new FieldSegment("速度", bodyStart + 18, 2, hex(unescaped, bodyStart + 18, 2),
            String.format("%.1f km/h", speed), "WORD，单位 1/10 km/h", "body"));

        int direction = readUInt16(unescaped, bodyStart + 20);
        fields.add(new FieldSegment("方向", bodyStart + 20, 2, hex(unescaped, bodyStart + 20, 2),
            direction + "°", "0~359 度，正北为 0，顺时针递增", "body"));

        String time = bcdToTime(unescaped, bodyStart + 22, 6);
        fields.add(new FieldSegment("时间", bodyStart + 22, 6, hex(unescaped, bodyStart + 22, 6),
            time, "BCD[6]，格式 YY-MM-DD-hh-mm-ss（UTC+8）", "body"));

        // ---- 校验码 + 帧尾 ----
        int checkIdx = unescaped.length - 2;
        fields.add(new FieldSegment("校验码", checkIdx, 1, hex(unescaped, checkIdx, 1),
            String.format("0x%02X", unescaped[checkIdx] & 0xFF),
            "从消息头首字节起到校验码前一字节止逐字节异或", "tail"));

        fields.add(new FieldSegment("帧尾", checkIdx + 1, 1, hex(unescaped, checkIdx + 1, 1),
            "0x7E", "JT/T 808 报文结束定界符", "tail"));

        summary.put("经度", String.format("%.6f°", longitude));
        summary.put("纬度", String.format("%.6f°", latitude));
        summary.put("速度", String.format("%.1f km/h", speed));
        summary.put("方向", direction + "°");
        summary.put("高程", altitude + " m");
        summary.put("定位时间", time);
        summary.put("报警状态", alarmDesc(alarm));
        summary.put("ACC", (status & 0x01) != 0 ? "开" : "关");
        summary.put("定位", (status & 0x02) != 0 ? "已定位" : "未定位");

        result.setFields(fields);
        result.setSummary(summary);
        return result;
    }

    // ============================================================
    //  下行：构造 0x8201 位置信息查询指令
    // ============================================================
    public CommandResult buildQueryPosition(String deviceId) {
        if (deviceId == null || !deviceId.matches("\\d{1,12}")) {
            return CommandResult.fail("终端手机号必须为 1-12 位数字（BCD 编码）");
        }
        String padded = padBcdPhone(deviceId);

        ByteBuf buf = null;
        try {
            buf = commandFactory.createCommand(CommandType.QUERY_POSITION, new Object[]{padded});
            byte[] bytes = ByteBufUtil.getBytes(buf);

            // 库返回的字节流已经做过转义，先反转义一次以便给前端展示结构清晰的形态
            byte[] inner = new byte[bytes.length - 2];
            System.arraycopy(bytes, 1, inner, 0, bytes.length - 2);
            byte[] unescapedInner = unescape(inner);
            byte[] unescaped = new byte[unescapedInner.length + 2];
            unescaped[0] = 0x7E;
            System.arraycopy(unescapedInner, 0, unescaped, 1, unescapedInner.length);
            unescaped[unescaped.length - 1] = 0x7E;

            List<FieldSegment> fields = new ArrayList<>();
            fields.add(new FieldSegment("帧头", 0, 1, hex(unescaped, 0, 1),
                "0x7E", "JT/T 808 报文起始定界符", "header"));

            fields.add(new FieldSegment("消息 ID", 1, 2, hex(unescaped, 1, 2),
                "0x8201 (位置信息查询)", "平台主动向终端查询当前位置", "header"));

            int bodyProps = ((unescaped[3] & 0xFF) << 8) | (unescaped[4] & 0xFF);
            int bodyLen = bodyProps & 0x03FF;
            fields.add(new FieldSegment("消息体属性", 3, 2, hex(unescaped, 3, 2),
                String.format("消息体长度=%d 字节", bodyLen),
                "0x8201 无消息体，长度为 0", "header"));

            fields.add(new FieldSegment("终端手机号", 5, 6, hex(unescaped, 5, 6),
                padded, "目标车辆 SIM 卡号（BCD 编码）", "header"));

            int seq = ((unescaped[11] & 0xFF) << 8) | (unescaped[12] & 0xFF);
            fields.add(new FieldSegment("消息流水号", 11, 2, hex(unescaped, 11, 2),
                String.valueOf(seq), "平台递增的消息序号，终端应答时回带", "header"));

            int checkIdx = unescaped.length - 2;
            fields.add(new FieldSegment("校验码", checkIdx, 1, hex(unescaped, checkIdx, 1),
                String.format("0x%02X", unescaped[checkIdx] & 0xFF),
                "消息头到校验码前一字节逐字节异或", "tail"));

            fields.add(new FieldSegment("帧尾", checkIdx + 1, 1, hex(unescaped, checkIdx + 1, 1),
                "0x7E", "JT/T 808 报文结束定界符", "tail"));

            CommandResult result = new CommandResult();
            result.setSuccess(true);
            result.setMessage("构造成功");
            result.setHex(bytesToHex(unescaped));
            result.setFields(fields);
            return result;
        } catch (Exception e) {
            return CommandResult.fail("构造指令失败: " + e.getMessage());
        } finally {
            if (buf != null) ReferenceCountUtil.release(buf);
        }
    }

    // ============================================================
    //  辅助方法
    // ============================================================
    private static byte[] hexToBytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02X", b & 0xFF));
        return sb.toString();
    }

    private static String hex(byte[] arr, int offset, int len) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) sb.append(String.format("%02X", arr[offset + i] & 0xFF));
        return sb.toString();
    }

    private static byte[] unescape(byte[] in) {
        List<Byte> out = new ArrayList<>(in.length);
        for (int i = 0; i < in.length; i++) {
            if ((in[i] & 0xFF) == 0x7D && i + 1 < in.length) {
                int next = in[i + 1] & 0xFF;
                if (next == 0x02) { out.add((byte) 0x7E); i++; continue; }
                if (next == 0x01) { out.add((byte) 0x7D); i++; continue; }
            }
            out.add(in[i]);
        }
        byte[] arr = new byte[out.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = out.get(i);
        return arr;
    }

    private static String bcdToString(byte[] arr, int offset, int len) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) {
            int b = arr[offset + i] & 0xFF;
            sb.append((b >> 4) & 0x0F).append(b & 0x0F);
        }
        // 去掉前导 0
        String s = sb.toString().replaceFirst("^0+", "");
        return s.isEmpty() ? "0" : s;
    }

    private static String bcdToTime(byte[] arr, int offset, int len) {
        StringBuilder raw = new StringBuilder();
        for (int i = 0; i < len; i++) {
            int b = arr[offset + i] & 0xFF;
            raw.append(String.format("%02d", ((b >> 4) & 0x0F) * 10 + (b & 0x0F)));
        }
        // raw = YYMMDDhhmmss
        if (raw.length() < 12) return raw.toString();
        return "20" + raw.substring(0, 2) + "-" + raw.substring(2, 4) + "-" +
                raw.substring(4, 6) + " " + raw.substring(6, 8) + ":" +
                raw.substring(8, 10) + ":" + raw.substring(10, 12);
    }

    private static long readUInt32(byte[] arr, int offset) {
        return ((arr[offset] & 0xFFL) << 24) | ((arr[offset + 1] & 0xFFL) << 16) |
                ((arr[offset + 2] & 0xFFL) << 8) | (arr[offset + 3] & 0xFFL);
    }

    private static int readUInt16(byte[] arr, int offset) {
        return ((arr[offset] & 0xFF) << 8) | (arr[offset + 1] & 0xFF);
    }

    private static String padBcdPhone(String phone) {
        if (phone.length() >= 12) return phone.substring(phone.length() - 12);
        StringBuilder sb = new StringBuilder();
        for (int i = phone.length(); i < 12; i++) sb.append('0');
        sb.append(phone);
        return sb.toString();
    }

    private static String alarmDesc(long alarm) {
        if (alarm == 0) return "无报警 (0x" + Long.toHexString(alarm).toUpperCase() + ")";
        List<String> hits = new ArrayList<>();
        if ((alarm & 0x01) != 0) hits.add("紧急报警");
        if ((alarm & 0x02) != 0) hits.add("超速");
        if ((alarm & 0x04) != 0) hits.add("疲劳驾驶");
        if ((alarm & 0x08) != 0) hits.add("危险预警");
        if ((alarm & 0x10) != 0) hits.add("GNSS 故障");
        if (hits.isEmpty()) hits.add("其他");
        return String.join("、", hits) + " (0x" + String.format("%08X", alarm) + ")";
    }

    private static String statusDesc(long status) {
        List<String> parts = new ArrayList<>();
        parts.add("ACC " + ((status & 0x01) != 0 ? "开" : "关"));
        parts.add((status & 0x02) != 0 ? "已定位" : "未定位");
        parts.add((status & 0x04) != 0 ? "南纬" : "北纬");
        parts.add((status & 0x08) != 0 ? "西经" : "东经");
        return String.join("、", parts);
    }
}
