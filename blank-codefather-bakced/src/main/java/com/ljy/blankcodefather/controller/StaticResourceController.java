package com.ljy.blankcodefather.controller;

import com.ljy.blankcodefather.constant.AppConstant;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

/**
 * 【功能说明】
 * 静态资源预览控制器。
 * 负责根据部署ID (deployKey) 安全地返回服务器上的静态文件（HTML、JS、CSS、图片等）。
 *
 * 【设计原则】
 * 1. 安全性：严防路径遍历攻击。
 * 2. 健壮性：完善的日志和异常处理。
 * 3. 性能：添加浏览器缓存支持。
 */
@Slf4j // 【企业级规范】自动生成日志对象 log，替代 System.out.println
@RestController
@RequestMapping("/static")
public class StaticResourceController {

    // 定义文件存储的根目录（从常量类读取）
    private static final String PREVIEW_ROOT_DIR = AppConstant.CODE_OUTPUT_ROOT_DIR;

    /**
     * 可视化编辑桥接脚本，注入到预览页面的 index.html 中。
     * 负责与父页面（AppChatPage.vue）通过 postMessage 通信：
     * 1. 页面加载后发送 BC_VISUAL_EDIT_BRIDGE_READY
     * 2. 接收 BC_VISUAL_EDIT_MODE 进入/退出元素点选模式
     * 3. 点选后发送 BC_VISUAL_ELEMENT_SELECTED 回传元素信息
     */
    private static final String VISUAL_EDIT_BRIDGE_SCRIPT = """
        <script>
        (function() {
          'use strict';
          var HOVER_CLASS = '__bc-visual-edit-hover__';
          var isEditMode = false;
          var selectedElement = null;

          function sendToParent(type, payload) {
            if (window.parent !== window) {
              window.parent.postMessage({ type: type, payload: payload }, '*');
            }
          }

          function generateCssSelector(el) {
            if (el.id) return '#' + el.id;
            var path = [];
            var cur = el;
            while (cur && cur !== document.body) {
              var tag = cur.tagName.toLowerCase();
              if (cur.id) {
                path.unshift('#' + cur.id);
                break;
              }
              var sameTagSiblings = Array.from(cur.parentNode ? cur.parentNode.children : [])
                .filter(function(s) { return s.tagName === cur.tagName; });
              if (sameTagSiblings.length > 1) {
                var idx = Array.from(cur.parentNode.children).indexOf(cur) + 1;
                tag += ':nth-child(' + idx + ')';
              }
              path.unshift(tag);
              cur = cur.parentNode;
            }
            return path.join(' > ');
          }

          function getDomPath(el) {
            var path = [];
            var cur = el;
            while (cur && cur !== document.body) {
              var tag = cur.tagName.toLowerCase();
              var idx = Array.from(cur.parentNode ? cur.parentNode.children : [])
                .filter(function(s) { return s.tagName === cur.tagName; })
                .indexOf(cur) + 1;
              path.unshift(tag + '[' + idx + ']');
              cur = cur.parentNode;
            }
            return path.join(' > ');
          }

          function findContainer(el) {
            var cur = el;
            while (cur && cur !== document.body) {
              var tag = cur.tagName.toLowerCase();
              if (tag === 'section' || tag === 'article' || tag === 'div' || tag === 'main' || tag === 'header' || tag === 'footer') {
                if (cur.children.length >= 2) return cur;
              }
              cur = cur.parentNode;
            }
            return el.parentNode || el;
          }

          function truncate(str, maxLen) {
            if (!str) return '';
            str = str.replace(/\\s+/g, ' ').trim();
            return str.length > maxLen ? str.substring(0, maxLen) + '...' : str;
          }

          function addHoverStyle() {
            if (document.getElementById('__bc-visual-edit-style__')) return;
            var style = document.createElement('style');
            style.id = '__bc-visual-edit-style__';
            style.textContent = '.' + HOVER_CLASS + ' { outline: 2px dashed #ff6b6b !important; outline-offset: 2px !important; cursor: pointer !important; }';
            document.head.appendChild(style);
          }

          function removeHoverStyle() {
            var style = document.getElementById('__bc-visual-edit-style__');
            if (style) style.remove();
          }

          function clearHover() {
            document.querySelectorAll('.' + HOVER_CLASS).forEach(function(el) {
              el.classList.remove(HOVER_CLASS);
            });
          }

          function onMouseOver(e) {
            if (!isEditMode) return;
            var target = e.target;
            if (!target || target === document.body || target === document.documentElement) return;
            clearHover();
            target.classList.add(HOVER_CLASS);
          }

          function onMouseOut(e) {
            if (!isEditMode) return;
            var target = e.target;
            if (target) target.classList.remove(HOVER_CLASS);
          }

          function onClick(e) {
            if (!isEditMode) return;
            var target = e.target;
            if (!target || target === document.body || target === document.documentElement) return;
            e.preventDefault();
            e.stopPropagation();

            var container = findContainer(target);
            var cssSelector = generateCssSelector(target);
            var containerSelector = generateCssSelector(container);

            sendToParent('BC_VISUAL_ELEMENT_SELECTED', {
              elementTag: target.tagName.toLowerCase(),
              elementText: truncate(target.innerText, 120),
              cssSelector: cssSelector,
              domPath: getDomPath(target),
              outerHtml: truncate(target.outerHTML, 800),
              containerSelector: containerSelector,
              containerTextSummary: truncate(container.innerText, 200),
              pagePath: window.location.pathname
            });
          }

          function setEditMode(enabled) {
            isEditMode = !!enabled;
            if (isEditMode) {
              addHoverStyle();
              document.addEventListener('mouseover', onMouseOver, true);
              document.addEventListener('mouseout', onMouseOut, true);
              document.addEventListener('click', onClick, true);
            } else {
              clearHover();
              removeHoverStyle();
              document.removeEventListener('mouseover', onMouseOver, true);
              document.removeEventListener('mouseout', onMouseOut, true);
              document.removeEventListener('click', onClick, true);
            }
          }

          window.addEventListener('message', function(event) {
            var data = event.data || {};
            if (data.type === 'BC_VISUAL_EDIT_MODE') {
              setEditMode(data.enabled);
            }
          });

          if (document.readyState === 'complete' || document.readyState === 'interactive') {
            sendToParent('BC_VISUAL_EDIT_BRIDGE_READY', {});
          } else {
            window.addEventListener('DOMContentLoaded', function() {
              sendToParent('BC_VISUAL_EDIT_BRIDGE_READY', {});
            });
          }
        })();
        </script>""";

    /**
     * 提供静态文件访问服务。
     *
     * 访问示例：GET /static/abc123/index.html
     *
     * @param deployKey 唯一部署标识（相当于项目文件夹名），由路径变量传入
     * @param request   HTTP请求对象，用于获取完整的请求路径
     * @return 文件资源或错误状态码
     */
    @GetMapping("/{deployKey}/**")
    public ResponseEntity<Resource> serveStaticResource(
            @PathVariable String deployKey,
            HttpServletRequest request) {

        // 1. 解析请求路径，提取用户真正想访问的文件部分
        // 例如：请求是 /static/abc123/css/style.css
        // fullPath 就是 /static/abc123/css/style.css
        String fullPath = (String) request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE);

        // 截取掉前缀 "/static/{deployKey}"，得到资源相对路径：/css/style.css
        String baseMapping = "/static/" + deployKey;
        String resourcePath = fullPath.substring(baseMapping.length());

        log.debug("收到静态资源请求 | deployKey: {}, 请求路径: {}", deployKey, fullPath);

        try {
            // 2. 处理特殊情况：如果访问的是目录根路径（没写具体文件名）

            // 情况 A：路径完全为空（例如访问 /static/abc123），自动补全斜杠并重定向
            if (resourcePath.isEmpty()) {
                String redirectUrl = UriComponentsBuilder.fromUriString(request.getRequestURI())
                        .path("/")
                        .build().toUriString();
                log.info("路径为空，执行301重定向到: {}", redirectUrl);

                HttpHeaders headers = new HttpHeaders();
                headers.add("Location", redirectUrl);
                return new ResponseEntity<>(headers, HttpStatus.MOVED_PERMANENTLY);
            }

            // 情况 B：路径是 "/"（例如访问 /static/abc123/），默认返回 index.html
            if (resourcePath.equals("/")) {
                resourcePath = "/index.html";
                log.debug("访问目录根路径，默认指向 index.html");
            }

            // ---------------------------------------------------------
            // 【核心安全加固】3. 构建安全的文件路径（防止路径遍历攻击）
            // ---------------------------------------------------------

            // 步骤 A：将根目录转换为“绝对路径”并“规范化”（去掉 ../ 之类的东西）
            Path rootDir = Paths.get(PREVIEW_ROOT_DIR).toAbsolutePath().normalize();

            // 步骤 B：拼接最终文件路径
            // resolve 方法是安全的路径拼接，比直接用 + "/" 好一万倍
            Path targetFile = rootDir.resolve(deployKey).resolve(resourcePath.substring(1)) // substring(1) 去掉开头的 "/"
                    .toAbsolutePath().normalize();

            log.debug("解析后的物理文件路径: {}", targetFile);

            // 步骤 C：【关键防线】检查最终路径是否在根目录之内
            // 如果用户传入 ../../../../etc/passwd，这里就能检测出来并拦截！
            if (!targetFile.startsWith(rootDir)) {
                log.warn("【安全警告】检测到非法路径访问尝试！请求路径: {}", fullPath);
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build(); // 返回 403 禁止访问
            }

            // 4. 检查文件是否存在且是一个文件（不是文件夹）
            File file = targetFile.toFile();
            if (!file.exists() || !file.isFile()) {
                log.info("文件未找到: {}", targetFile);
                return ResponseEntity.notFound().build(); // 返回 404
            }

            // 5. 自动识别文件类型（Content-Type）
            // 【改进】不再自己写 if-else 判断后缀，利用 Spring 自带的强大工具类，支持上千种文件类型
            MediaType mediaType = MediaTypeFactory.getMediaType(file.getName())
                    .orElse(MediaType.APPLICATION_OCTET_STREAM); // 识别不出来就默认是二进制流

            // 6. 对 index.html 动态注入可视化编辑桥接脚本
            Resource resource;
            if ("index.html".equalsIgnoreCase(file.getName())) {
                String htmlContent = Files.readString(targetFile, StandardCharsets.UTF_8);
                String injectedHtml = injectVisualEditBridge(htmlContent);
                resource = new ByteArrayResource(injectedHtml.getBytes(StandardCharsets.UTF_8));
                // index.html 不缓存，确保桥接脚本始终存在
                return ResponseEntity.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .body(resource);
            } else {
                resource = new FileSystemResource(file);
            }

            // 7. 构建返回结果
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    // 【性能优化】设置浏览器缓存：让浏览器把文件存1小时，不用每次都来服务器要
                    .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
                    .body(resource);

        } catch (Exception e) {
            // 【规范】捕获异常必须打日志，记录堆栈信息，方便排查问题
            log.error("处理静态资源请求时发生服务器内部错误 | deployKey: {}, 路径: {}", deployKey, fullPath, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * 将可视化编辑桥接脚本注入到 HTML 内容中。
     * 优先在 </body> 前插入，如果没有则在 </html> 前插入，如果都没有则追加到末尾。
     */
    private String injectVisualEditBridge(String htmlContent) {
        if (htmlContent == null) {
            return VISUAL_EDIT_BRIDGE_SCRIPT;
        }
        int insertPos = htmlContent.toLowerCase().lastIndexOf("</body>");
        if (insertPos > 0) {
            return htmlContent.substring(0, insertPos) + VISUAL_EDIT_BRIDGE_SCRIPT + htmlContent.substring(insertPos);
        }
        insertPos = htmlContent.toLowerCase().lastIndexOf("</html>");
        if (insertPos > 0) {
            return htmlContent.substring(0, insertPos) + VISUAL_EDIT_BRIDGE_SCRIPT + htmlContent.substring(insertPos);
        }
        return htmlContent + VISUAL_EDIT_BRIDGE_SCRIPT;
    }
}