package com.ljy.blankcodefather.constant;

public interface AppConstant {
    Integer DEFAULT_APP_PRIORITY = 0;
    Integer BEST_APP_PRIORITY = 99;

    String CODE_OUTPUT_ROOT_DIR = System.getProperty("user.dir") + "/tmp/code_output";
    String CODE_DEPLOY_ROOT_DIR = System.getProperty("user.dir") + "/tmp/code_deploy";
    String CODE_SCREENSHOT_ROOT_DIR = System.getProperty("user.dir") + "/tmp/code_screenshot";

    String CODE_DEPLOY_HOST = "http://localhost";
}
