package com.example.backend.common;

import java.util.List;

public class PageResult<T> {
    private boolean success;
    private String message;
    private List<T> records;
    private long total;
    private long page;
    private long size;

    public PageResult() {
    }

    public PageResult(boolean success, String message, List<T> records, long total, long page, long size) {
        this.success = success;
        this.message = message;
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public static <T> PageResult<T> ok(List<T> records, long total, long page, long size) {
        return new PageResult<>(true, "查询成功", records, total, page, size);
    }

    public static <T> PageResult<T> fail(String message) {
        return new PageResult<>(false, message, List.of(), 0, 0, 0);
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<T> getRecords() {
        return records;
    }

    public void setRecords(List<T> records) {
        this.records = records;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public long getPage() {
        return page;
    }

    public void setPage(long page) {
        this.page = page;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }
}