package com.movie.utils; // 注意这里改成你实际的包名

import lombok.Data;

@Data
public class Result<T> {
    private Integer code; // 状态码，比如 200 表示成功，500 表示失败
    private String msg;   // 提示信息
    private T data;       // 真正要返回的数据 (比如电影列表)

    // 成功时的快捷返回方法
    public static <T> Result<T> success(T data) {
        Result<T> result = new Result<>();
        result.setCode(200); // 200是HTTP标准的成功状态码
        result.setMsg("请求成功");
        result.setData(data);
        return result;
    }

    // 失败时的快捷返回方法
    public static <T> Result<T> error(Integer code, String msg) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMsg(msg);
        return result;
    }
}