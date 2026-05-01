package com.ljy.blankcodefather.service;

import jakarta.servlet.http.HttpServletResponse;

/**
 * 项目源码下载服务
 */
public interface ProjectDownloadService {

    /**
     * 将指定项目目录打包为 zip 并写入响应流
     *
     * @param projectPath       项目根目录
     * @param downloadFileName  下载文件名（不含 .zip）
     * @param response          响应
     */
    void downloadProjectAsZip(String projectPath, String downloadFileName, HttpServletResponse response);
}
