package com.incarcloud.rooster.demo.dto;

import java.util.List;
import java.util.Map;

/**
 * 上行报文解析结果
 */
public class ParseResult {

    private boolean success;
    private String message;

    private String originalHex;    // 用户输入的原始 hex（含转义）
    private String unescapedHex;   // 反转义后的 hex（用于显示和高亮）

    private List<FieldSegment> fields;
    private Map<String, Object> summary;

    public static ParseResult fail(String msg) {
        ParseResult r = new ParseResult();
        r.success = false;
        r.message = msg;
        return r;
    }

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getOriginalHex() { return originalHex; }
    public void setOriginalHex(String originalHex) { this.originalHex = originalHex; }

    public String getUnescapedHex() { return unescapedHex; }
    public void setUnescapedHex(String unescapedHex) { this.unescapedHex = unescapedHex; }

    public List<FieldSegment> getFields() { return fields; }
    public void setFields(List<FieldSegment> fields) { this.fields = fields; }

    public Map<String, Object> getSummary() { return summary; }
    public void setSummary(Map<String, Object> summary) { this.summary = summary; }
}
