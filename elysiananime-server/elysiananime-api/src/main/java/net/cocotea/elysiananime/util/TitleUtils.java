package net.cocotea.elysiananime.util;

import cn.hutool.core.util.StrUtil;
import net.cocotea.elysiananime.api.anime.model.po.AniOpus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Pattern;

/**
 * 标题处理工具类
 * 用于统一处理番剧标题的展示、文件系统安全等问题
 *
 * @author CoCoTea
 * @version 2.0.0
 */
public class TitleUtils {
    private static final Logger logger = LoggerFactory.getLogger(TitleUtils.class);

    private static final String DEFAULT_TITLE = "未知番剧";
    private static final String DEFAULT_FOLDER_PREFIX = "OPUS_";

    private static final Pattern ILLEGAL_CHARS_PATTERN = Pattern.compile("[\\\\/:*?\"<>|]");
    private static final Pattern CONTROL_CHARS_PATTERN = Pattern.compile("[\\x00-\\x1F\\x7F]");
    private static final Pattern MULTIPLE_SPACES_PATTERN = Pattern.compile("\\s+");

    private static final int MAX_FOLDER_NAME_LENGTH = 100;

    /**
     * 获取安全的显示标题
     * 优先级：nameCn > nameOriginal > 默认值
     *
     * @param opus 作品对象
     * @return 安全的显示标题
     */
    public static String getSafeDisplayTitle(AniOpus opus) {
        if (opus == null) {
            return DEFAULT_TITLE;
        }
        return getSafeDisplayTitle(opus.getNameCn(), opus.getNameOriginal());
    }

    /**
     * 获取安全的显示标题
     * 优先级：nameCn > nameOriginal > 默认值
     *
     * @param nameCn       中文名
     * @param nameOriginal 原名
     * @return 安全的显示标题
     */
    public static String getSafeDisplayTitle(String nameCn, String nameOriginal) {
        if (StrUtil.isNotBlank(nameCn)) {
            return nameCn.trim();
        }
        if (StrUtil.isNotBlank(nameOriginal)) {
            return nameOriginal.trim();
        }
        return DEFAULT_TITLE;
    }

    /**
     * 获取安全的文件夹名称
     * 会处理：
     * 1. 空标题 - 使用默认前缀
     * 2. 非法字符 - 移除或替换
     * 3. 过长名称 - 截断
     * 4. 控制字符 - 移除
     *
     * @param opus 作品对象
     * @return 安全的文件夹名称
     */
    public static String getSafeFolderName(AniOpus opus) {
        if (opus == null) {
            return generateFallbackFolderName(null);
        }
        return getSafeFolderName(opus.getNameCn(), opus.getNameOriginal(), opus.getId());
    }

    /**
     * 获取安全的文件夹名称
     *
     * @param nameCn       中文名
     * @param nameOriginal 原名
     * @param id           作品ID（用于兜底）
     * @return 安全的文件夹名称
     */
    public static String getSafeFolderName(String nameCn, String nameOriginal, Object id) {
        String baseName = getSafeDisplayTitle(nameCn, nameOriginal);

        if (DEFAULT_TITLE.equals(baseName) || StrUtil.isBlank(baseName)) {
            return generateFallbackFolderName(id);
        }

        String sanitized = sanitizeForFileSystem(baseName);

        if (StrUtil.isBlank(sanitized)) {
            return generateFallbackFolderName(id);
        }

        if (sanitized.length() > MAX_FOLDER_NAME_LENGTH) {
            sanitized = sanitized.substring(0, MAX_FOLDER_NAME_LENGTH);
        }

        sanitized = sanitized.trim();

        if (StrUtil.isBlank(sanitized)) {
            return generateFallbackFolderName(id);
        }

        return sanitized;
    }

    /**
     * 清理字符串以适应文件系统
     * 移除或替换非法字符、控制字符等
     *
     * @param input 原始字符串
     * @return 清理后的字符串
     */
    public static String sanitizeForFileSystem(String input) {
        if (StrUtil.isBlank(input)) {
            return "";
        }

        String result = input;

        result = ILLEGAL_CHARS_PATTERN.matcher(result).replaceAll("_");

        result = CONTROL_CHARS_PATTERN.matcher(result).replaceAll("");

        result = MULTIPLE_SPACES_PATTERN.matcher(result).replaceAll(" ");

        result = result.trim();

        if (result.equals(".") || result.equals("..")) {
            return "";
        }

        if (result.endsWith(".")) {
            result = result.substring(0, result.length() - 1);
        }

        return result;
    }

    /**
     * 检查字符串是否包含文件系统非法字符
     *
     * @param input 待检查字符串
     * @return true 包含非法字符，false 不包含
     */
    public static boolean containsIllegalChars(String input) {
        if (StrUtil.isBlank(input)) {
            return false;
        }
        return ILLEGAL_CHARS_PATTERN.matcher(input).find();
    }

    /**
     * 生成兜底的文件夹名称
     * 当所有标题都不可用时使用
     *
     * @param id 可选的ID，用于生成唯一名称
     * @return 兜底文件夹名称
     */
    private static String generateFallbackFolderName(Object id) {
        if (id != null) {
            return DEFAULT_FOLDER_PREFIX + id;
        }
        return DEFAULT_FOLDER_PREFIX + System.currentTimeMillis();
    }

    /**
     * 获取用于日志记录的安全标题
     * 与 getSafeDisplayTitle 相同，但明确表示用于日志目的
     *
     * @param opus 作品对象
     * @return 安全的日志标题
     */
    public static String getSafeLogTitle(AniOpus opus) {
        return getSafeDisplayTitle(opus);
    }

    /**
     * 检查标题是否为空或仅包含默认值
     *
     * @param nameCn       中文名
     * @param nameOriginal 原名
     * @return true 标题为空或默认，false 有有效标题
     */
    public static boolean isTitleMissing(String nameCn, String nameOriginal) {
        return StrUtil.isBlank(nameCn) && StrUtil.isBlank(nameOriginal);
    }

    /**
     * 检查作品是否有有效的中文名
     *
     * @param opus 作品对象
     * @return true 有有效中文名，false 没有
     */
    public static boolean hasValidNameCn(AniOpus opus) {
        return opus != null && StrUtil.isNotBlank(opus.getNameCn());
    }

    /**
     * 检查作品是否有有效的原名
     *
     * @param opus 作品对象
     * @return true 有有效原名，false 没有
     */
    public static boolean hasValidNameOriginal(AniOpus opus) {
        return opus != null && StrUtil.isNotBlank(opus.getNameOriginal());
    }
}
