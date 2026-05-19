package com.incarcloud.rooster.demo.dto;

/**
 * 报文字段切片：描述某段字节对应的语义，用于前端字节高亮拆解
 */
public class FieldSegment {

    private String name;          // 字段中文名
    private int start;            // 起始字节下标
    private int length;           // 字节长度
    private String rawHex;        // 该段原始 hex
    private String value;         // 解析后人类可读的值
    private String description;   // 字段说明
    private String category;      // header / body / tail

    public FieldSegment() {}

    public FieldSegment(String name, int start, int length, String rawHex,
                        String value, String description, String category) {
        this.name = name;
        this.start = start;
        this.length = length;
        this.rawHex = rawHex;
        this.value = value;
        this.description = description;
        this.category = category;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getStart() { return start; }
    public void setStart(int start) { this.start = start; }

    public int getLength() { return length; }
    public void setLength(int length) { this.length = length; }

    public String getRawHex() { return rawHex; }
    public void setRawHex(String rawHex) { this.rawHex = rawHex; }

    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
}
