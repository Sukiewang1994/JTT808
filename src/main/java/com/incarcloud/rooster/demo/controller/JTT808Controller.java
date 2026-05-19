package com.incarcloud.rooster.demo.controller;

import com.incarcloud.rooster.demo.dto.CommandRequest;
import com.incarcloud.rooster.demo.dto.CommandResult;
import com.incarcloud.rooster.demo.dto.ParseResult;
import com.incarcloud.rooster.demo.service.JTT808DemoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/jtt808")
public class JTT808Controller {

    @Autowired
    private JTT808DemoService service;

    @PostMapping("/parse")
    public ParseResult parse(@RequestBody Map<String, String> body) {
        return service.parsePositionUpload(body.getOrDefault("hex", ""));
    }

    @PostMapping("/command/query-position")
    public CommandResult queryPosition(@RequestBody CommandRequest req) {
        return service.buildQueryPosition(req.getDeviceId());
    }

    /**
     * 提供前端用的示例报文，避免演示现场手动输入。
     * 这里动态拼接出合法的 0x0200 报文（含正确校验码）。
     */
    @GetMapping("/samples")
    public Map<String, Object> samples() {
        Map<String, Object> samples = new LinkedHashMap<>();
        samples.put("beijing_normal", sample(
            "北京西二旗附近，正常行驶 60 km/h",
            "013300312707", 1,
            0x00000000L,          // 无报警
            0x00000003L,          // ACC 开 + 已定位
            40050678L,            // 纬度 40.050678
            116321873L,           // 经度 116.321873
            85,                   // 高程 85m
            600,                  // 速度 60 km/h（×10）
            90,                   // 方向 正东
            "260519104530"));     // 2026-05-19 10:45:30
        samples.put("shanghai_overspeed", sample(
            "上海陆家嘴附近，超速报警 120 km/h",
            "013300312707", 2,
            0x00000002L,          // 超速报警
            0x00000003L,
            31239696L,            // 纬度 31.239696
            121499718L,           // 经度 121.499718
            12,
            1200,                 // 120 km/h
            45,
            "260519110215"));
        samples.put("guangzhou_acc_off", sample(
            "广州天河，ACC 关、车辆静止",
            "013300312707", 3,
            0x00000000L,
            0x00000002L,          // 仅已定位，ACC 关
            23129163L,
            113264436L,
            18,
            0,
            0,
            "260519080000"));

        return samples;
    }

    private static Map<String, String> sample(String label, String phone, int seq,
                                              long alarm, long status,
                                              long lat, long lng,
                                              int altitude, int speed, int direction,
                                              String timeBcd) {
        byte[] body = new byte[28];
        writeUInt32(body, 0, alarm);
        writeUInt32(body, 4, status);
        writeUInt32(body, 8, lat);
        writeUInt32(body, 12, lng);
        writeUInt16(body, 16, altitude);
        writeUInt16(body, 18, speed);
        writeUInt16(body, 20, direction);
        writeBcd(body, 22, timeBcd);

        byte[] header = new byte[12];
        // 消息 ID
        header[0] = 0x02; header[1] = 0x00;
        // 消息体属性（长度=28）
        int bodyLen = body.length;
        header[2] = (byte) ((bodyLen >> 8) & 0xFF);
        header[3] = (byte) (bodyLen & 0xFF);
        // 终端手机号 BCD
        String paddedPhone = padPhone(phone);
        writeBcd(header, 4, paddedPhone);
        // 流水号
        header[10] = (byte) ((seq >> 8) & 0xFF);
        header[11] = (byte) (seq & 0xFF);

        byte[] content = new byte[header.length + body.length];
        System.arraycopy(header, 0, content, 0, header.length);
        System.arraycopy(body, 0, content, header.length, body.length);

        byte check = 0;
        for (byte b : content) check ^= b;

        StringBuilder sb = new StringBuilder();
        sb.append("7E");
        for (byte b : content) sb.append(String.format("%02X", b & 0xFF));
        sb.append(String.format("%02X", check & 0xFF));
        sb.append("7E");

        Map<String, String> m = new LinkedHashMap<>();
        m.put("label", label);
        m.put("hex", sb.toString());
        return m;
    }

    private static void writeUInt32(byte[] arr, int offset, long v) {
        arr[offset]     = (byte) ((v >> 24) & 0xFF);
        arr[offset + 1] = (byte) ((v >> 16) & 0xFF);
        arr[offset + 2] = (byte) ((v >> 8) & 0xFF);
        arr[offset + 3] = (byte) (v & 0xFF);
    }

    private static void writeUInt16(byte[] arr, int offset, int v) {
        arr[offset]     = (byte) ((v >> 8) & 0xFF);
        arr[offset + 1] = (byte) (v & 0xFF);
    }

    private static void writeBcd(byte[] arr, int offset, String digits) {
        // 每两个十进制数字组装成 1 字节
        for (int i = 0; i < digits.length() / 2; i++) {
            int hi = digits.charAt(i * 2) - '0';
            int lo = digits.charAt(i * 2 + 1) - '0';
            arr[offset + i] = (byte) ((hi << 4) | lo);
        }
    }

    private static String padPhone(String phone) {
        if (phone.length() >= 12) return phone.substring(phone.length() - 12);
        StringBuilder sb = new StringBuilder();
        for (int i = phone.length(); i < 12; i++) sb.append('0');
        sb.append(phone);
        return sb.toString();
    }
}
