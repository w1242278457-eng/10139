package net.cocotea.elysiananime.util;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import net.cocotea.elysiananime.api.anime.model.po.AniOpus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigInteger;
import java.util.regex.Pattern;

/**
 * 标题处理工具类
 * 用于统一处理番剧标题的展示、文件系统安全等问题
 *
 * @author CoCoTea
 * @version 3.0.0
 */
public class TitleUtils {
    private static final Logger logger = LoggerFactory.getLogger(TitleUtils.class);

    private static final String DEFAULT_TITLE = "未知番剧";
    private static final String DEFAULT_FOLDER_PREFIX = "OPUS_";
    private static final String ID_SEPARATOR = "_";

    private static final Pattern ILLEGAL_CHARS_PATTERN = Pattern.compile("[\\\\/:*?\"<>|]");
    private static final Pattern CONTROL_CHARS_PATTERN = Pattern.compile("[\\x00-\\x1F\\x7F]");
    private static final Pattern MULTIPLE_SPACES_PATTERN = Pattern.compile("\\s+");
    private static final Pattern MULTIPLE_UNDERSCORES_PATTERN = Pattern.compile("_+");
    private static final Pattern TRAILING_DOT_PATTERN = Pattern.compile("\\.+$");

    private static final int MAX_FOLDER_NAME_LENGTH = 80;
    private static final int TITLE_TRUNCATE_LENGTH = 60;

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
     * 1. 空标题 - 使用默认前缀 + ID
     * 2. 非法字符 - 移除或替换
     * 3. 过长名称 - 智能截断
     * 4. 控制字符 - 移除
     * 5. 重复名称 - 通过 ID 后缀区分
     *
     * 目录名格式：{清洗后的标题}_{ID}
     * 例如：进击的巨人_最终季_12345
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
     * @param id           作品ID（必须提供，用于唯一标识和兜底）
     * @return 安全的文件夹名称
     */
    public static String getSafeFolderName(String nameCn, String nameOriginal, Object id) {
        String idStr = id != null ? String.valueOf(id) : "";
        
        String baseName = getSafeDisplayTitle(nameCn, nameOriginal);

        if (DEFAULT_TITLE.equals(baseName) || StrUtil.isBlank(baseName)) {
            return generateFallbackFolderName(id);
        }

        String sanitized = sanitizeForFileSystem(baseName);

        if (StrUtil.isBlank(sanitized)) {
            return generateFallbackFolderName(id);
        }

        int maxTitleLength = TITLE_TRUNCATE_LENGTH;
        if (StrUtil.isNotBlank(idStr)) {
            maxTitleLength = TITLE_TRUNCATE_LENGTH - idStr.length() - ID_SEPARATOR.length();
        }
        
        if (maxTitleLength < 10) {
            maxTitleLength = 10;
        }

        if (sanitized.length() > maxTitleLength) {
            sanitized = smartTruncate(sanitized, maxTitleLength);
        }

        sanitized = sanitized.trim();

        if (StrUtil.isBlank(sanitized)) {
            return generateFallbackFolderName(id);
        }

        if (StrUtil.isNotBlank(idStr)) {
            sanitized = sanitized + ID_SEPARATOR + idStr;
        }

        if (sanitized.length() > MAX_FOLDER_NAME_LENGTH) {
            int keepLength = MAX_FOLDER_NAME_LENGTH - idStr.length() - ID_SEPARATOR.length();
            if (keepLength < 10) {
                keepLength = 10;
            }
            String truncated = smartTruncate(sanitized.substring(0, sanitized.length() - idStr.length() - ID_SEPARATOR.length()), keepLength);
            sanitized = truncated + ID_SEPARATOR + idStr;
        }

        return sanitized;
    }

    /**
     * 智能截断字符串
     * 优先在标点符号、空格处截断，保持语义完整性
     *
     * @param input       输入字符串
     * @param maxLength   最大长度
     * @return 截断后的字符串
     */
    private static String smartTruncate(String input, int maxLength) {
        if (StrUtil.isBlank(input) || input.length() <= maxLength) {
            return input;
        }

        String truncated = input.substring(0, maxLength);
        
        int lastSpace = truncated.lastIndexOf(' ');
        int lastComma = truncated.lastIndexOf(',');
        int lastPeriod = truncated.lastIndexOf('。');
        int lastExclamation = truncated.lastIndexOf('！');
        int lastQuestion = truncated.lastIndexOf('？');
        int lastDash = truncated.lastIndexOf('-');
        int lastUnderscore = truncated.lastIndexOf('_');
        int lastColon = truncated.lastIndexOf('：');
        int lastSemicolon = truncated.lastIndexOf('；');

        int bestCutPoint = -1;
        int[] candidates = {lastSpace, lastComma, lastPeriod, lastExclamation, 
                           lastQuestion, lastDash, lastUnderscore, lastColon, lastSemicolon};
        
        for (int candidate : candidates) {
            if (candidate > maxLength * 0.7 && candidate > bestCutPoint) {
                bestCutPoint = candidate;
            }
        }

        if (bestCutPoint > 0 && bestCutPoint < truncated.length()) {
            truncated = truncated.substring(0, bestCutPoint);
        }

        return truncated.trim();
    }

    /**
     * 从目录名中提取作品ID
     * 目录名格式：{标题}_{ID}
     *
     * @param folderName 目录名
     * @return 提取的ID，如果无法提取则返回null
     */
    public static BigInteger extractIdFromFolderName(String folderName) {
        if (StrUtil.isBlank(folderName)) {
            return null;
        }

        int lastUnderscore = folderName.lastIndexOf(ID_SEPARATOR);
        if (lastUnderscore == -1 || lastUnderscore == folderName.length() - 1) {
            return null;
        }

        String idStr = folderName.substring(lastUnderscore + 1);
        
        if (NumberUtil.isNumber(idStr)) {
            try {
                return new BigInteger(idStr);
            } catch (NumberFormatException e) {
                logger.warn("extractIdFromFolderName >>>>> 解析ID失败: {}", idStr);
                return null;
            }
        }

        return null;
    }

    /**
     * 清理字符串以适应文件系统
     * 移除或替换非法字符、控制字符等
     * 支持中文、日文、英文混排
     *
     * @param input 原始字符串
     * @return 清理后的字符串
     */
    public static String sanitizeForFileSystem(String input) {
        if (StrUtil.isBlank(input)) {
            return "";
        }

        String result = input;

        result = result.replace('\\', '_');
        result = result.replace('/', '_');
        result = result.replace(':', '_');
        result = result.replace('*', '_');
        result = result.replace('?', '_');
        result = result.replace('"', '_');
        result = result.replace('<', '_');
        result = result.replace('>', '_');
        result = result.replace('|', '_');

        result = result.replace('：', '_');
        result = result.replace('？', '_');
        result = result.replace('！', '_');
        result = result.replace('＂', '_');
        result = result.replace('＜', '_');
        result = result.replace('＞', '_');
        result = result.replace('｜', '_');
        result = result.replace('＼', '_');
        result = result.replace('／', '_');
        result = result.replace('＊', '_');

        result = CONTROL_CHARS_PATTERN.matcher(result).replaceAll("");

        result = MULTIPLE_SPACES_PATTERN.matcher(result).replaceAll(" ");
        result = MULTIPLE_UNDERSCORES_PATTERN.matcher(result).replaceAll("_");

        result = result.trim();

        if (StrUtil.isBlank(result) || result.equals(".") || result.equals("..")) {
            return "";
        }

        result = TRAILING_DOT_PATTERN.matcher(result).replaceAll("");

        result = result.trim();

        if (isWindowsReservedName(result)) {
            result = result + "_";
        }

        return result;
    }

    /**
     * 检查是否为 Windows 保留名称
     * Windows 不允许使用这些名称作为文件名
     *
     * @param name 待检查的名称
     * @return true 是保留名称，false 不是
     */
    private static boolean isWindowsReservedName(String name) {
        if (StrUtil.isBlank(name)) {
            return false;
        }
        
        String upperName = name.toUpperCase();
        
        String[] reservedNames = {
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
        };
        
        for (String reserved : reservedNames) {
            if (upperName.equals(reserved) || upperName.startsWith(reserved + ".")) {
                return true;
            }
        }
        
        return false;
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
