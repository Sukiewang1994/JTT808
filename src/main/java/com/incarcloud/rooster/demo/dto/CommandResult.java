package com.incarcloud.rooster.demo.dto;

import java.util.List;

/**
 * 下行指令构造结果
 */
public class CommandResult {

    private boolean success;
    private String message;
    private String hex;
    private List<FieldSegment> fields;

    public static CommandResult fail(String msg) {
        CommandResult r = new CommandResult();
        r.success = false;
        r.message = msg;
        return r;
    }

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getHex() { return hex; }
    public void setHex(String hex) { this.hex = hex; }

    public List<FieldSegment> getFields() { return fields; }
    public void setFields(List<FieldSegment> fields) { this.fields = fields; }
}
