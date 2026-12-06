package com.hrbcu.smartexam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hrbcu.smartexam.common.BizException;
import com.hrbcu.smartexam.common.JsonUtil;
import com.hrbcu.smartexam.common.PageResult;
import com.hrbcu.smartexam.dto.GenerateRequest;
import com.hrbcu.smartexam.dto.ImportResult;
import com.hrbcu.smartexam.dto.QuestionForm;
import com.hrbcu.smartexam.dto.QuestionVO;
import com.hrbcu.smartexam.dto.SimilarQuestionVO;
import com.hrbcu.smartexam.entity.KnowledgePoint;
import com.hrbcu.smartexam.entity.Question;
import com.hrbcu.smartexam.entity.Subject;
import com.hrbcu.smartexam.llm.LlmService;
import com.hrbcu.smartexam.llm.LocalAiEngine;
import com.hrbcu.smartexam.mapper.KnowledgePointMapper;
import com.hrbcu.smartexam.mapper.QuestionMapper;
import com.hrbcu.smartexam.mapper.SubjectMapper;
import com.hrbcu.smartexam.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 题库业务：检索、维护、Excel 导入导出、AI 命题与查重。
 */
@Service
@RequiredArgsConstructor
public class QuestionService {

    /** 导入错误只回传前若干条，前端提示区放不下更多。 */
    private static final int MAX_IMPORT_MESSAGES = 20;

    private static final String[] EXPORT_HEADERS = {
            "题型", "题干", "选项A", "选项B", "选项C", "选项D", "答案", "解析", "难度", "分值", "知识点"
    };

    private final QuestionMapper questionMapper;
    private final SubjectMapper subjectMapper;
    private final KnowledgePointMapper kpMapper;
    private final LlmService llmService;

    /**
     * 题库分页。列表需要科目名与知识点名，这里先批量查字典再组装，避免逐行查库。
     */
    public PageResult<QuestionVO> page(Long subjectId, String type, Integer difficulty, Long kpId,
                                       String keyword, String source, long page, long size) {
        long current = Math.max(page, 1);
        long limit = size < 1 ? 10 : Math.min(size, 200);
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                .eq(subjectId != null, Question::getSubjectId, subjectId)
                .eq(StringUtils.hasText(type), Question::getType, type)
                .eq(difficulty != null, Question::getDifficulty, difficulty)
                .eq(kpId != null, Question::getKpId, kpId)
                .like(StringUtils.hasText(keyword), Question::getStem, keyword)
                .eq(StringUtils.hasText(source), Question::getSource, source)
                .orderByDesc(Question::getId);
        Page<Question> result = questionMapper.selectPage(new Page<>(current, limit), wrapper);
        Page<QuestionVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(toVOList(result.getRecords()));
        return PageResult.of(voPage);
    }

    public QuestionVO detail(Long id) {
        Question question = questionMapper.selectById(id);
        if (question == null) {
            throw new BizException("题目不存在");
        }
        return toVOList(List.of(question)).get(0);
    }

    @Transactional
    public QuestionVO create(QuestionForm form) {
        Question question = new Question();
        applyForm(question, form);
        question.setSource("MANUAL");
        question.setStatus(1);
        question.setUsedCount(0);
        question.setCreatorId(SecurityUtils.currentId());
        questionMapper.insert(question);
        return detail(question.getId());
    }

    @Transactional
    public QuestionVO update(Long id, QuestionForm form) {
        Question exist = questionMapper.selectById(id);
        if (exist == null) {
            throw new BizException("题目不存在");
        }
        applyForm(exist, form);
        // 用 UpdateWrapper 显式 set 每个字段，updateById 会忽略 null，导致无法清空知识点或选项。
        questionMapper.update(null, new LambdaUpdateWrapper<Question>()
                .eq(Question::getId, id)
                .set(Question::getSubjectId, exist.getSubjectId())
                .set(Question::getKpId, exist.getKpId())
                .set(Question::getType, exist.getType())
                .set(Question::getStem, exist.getStem())
                .set(Question::getOptions, exist.getOptions())
                .set(Question::getAnswer, exist.getAnswer())
                .set(Question::getAnalysis, exist.getAnalysis())
                .set(Question::getDifficulty, exist.getDifficulty())
                .set(Question::getScore, exist.getScore())
                .set(Question::getUpdatedAt, LocalDateTime.now()));
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        if (questionMapper.selectById(id) == null) {
            throw new BizException("题目不存在");
        }
        questionMapper.deleteById(id);
    }

    @Transactional
    public void batchDelete(List<Long> ids) {
        List<Long> targets = ids == null ? List.of()
                : ids.stream().filter(Objects::nonNull).distinct().toList();
        if (targets.isEmpty()) {
            throw new BizException("请选择要删除的题目");
        }
        questionMapper.delete(new LambdaQueryWrapper<Question>().in(Question::getId, targets));
    }

    /**
     * Excel 导入。先逐行校验并缓存合法行，再解析科目：显式传了 subjectId 就用它，
     * 否则尝试由知识点名称反推唯一科目，避免在缺少科目上下文时把题目挂错科目。
     */
    public ImportResult importExcel(MultipartFile file, Long subjectId) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要导入的 Excel 文件");
        }
        if (subjectId != null && subjectMapper.selectById(subjectId) == null) {
            throw new BizException("科目不存在");
        }
        List<String> messages = new ArrayList<>();
        List<ParsedRow> rows = new ArrayList<>();
        int failed = 0;
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new BizException("Excel 中没有可读取的工作表");
            }
            DataFormatter formatter = new DataFormatter(Locale.CHINA);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || isBlankRow(row, formatter)) {
                    continue;
                }
                int rowNo = i + 1;
                String type = normalizeType(cellText(row, 0, formatter));
                if (type == null) {
                    failed++;
                    addMessage(messages, "第 " + rowNo + " 行：题型无法识别");
                    continue;
                }
                String stem = cellText(row, 1, formatter);
                if (!StringUtils.hasText(stem)) {
                    failed++;
                    addMessage(messages, "第 " + rowNo + " 行：题干不能为空");
                    continue;
                }
                List<Map<String, String>> options = new ArrayList<>();
                char optionKey = 'A';
                for (int column = 2; column <= 5; column++) {
                    String text = cellText(row, column, formatter);
                    if (StringUtils.hasText(text)) {
                        Map<String, String> option = new LinkedHashMap<>();
                        option.put("key", String.valueOf(optionKey));
                        option.put("text", text);
                        options.add(option);
                    }
                    optionKey++;
                }
                if (("SINGLE".equals(type) || "MULTI".equals(type)) && options.size() < 2) {
                    failed++;
                    addMessage(messages, "第 " + rowNo + " 行：选择题至少需要两个选项");
                    continue;
                }
                String answer = cellText(row, 6, formatter);
                if (!StringUtils.hasText(answer)) {
                    failed++;
                    addMessage(messages, "第 " + rowNo + " 行：答案不能为空");
                    continue;
                }
                String analysis = cellText(row, 7, formatter);
                Integer difficulty;
                String difficultyText = cellText(row, 8, formatter);
                if (!StringUtils.hasText(difficultyText)) {
                    difficulty = 3;
                } else {
                    try {
                        double value = Double.parseDouble(difficultyText);
                        difficulty = (int) value;
                        if (difficulty != value || difficulty < 1 || difficulty > 5) {
                            throw new NumberFormatException();
                        }
                    } catch (NumberFormatException e) {
                        failed++;
                        addMessage(messages, "第 " + rowNo + " 行：难度需为 1-5 的整数");
                        continue;
                    }
                }
                BigDecimal score;
                String scoreText = cellText(row, 9, formatter);
                if (!StringUtils.hasText(scoreText)) {
                    score = BigDecimal.valueOf(2);
                } else {
                    try {
                        score = new BigDecimal(scoreText);
                        if (score.compareTo(BigDecimal.ZERO) <= 0) {
                            throw new NumberFormatException();
                        }
                    } catch (NumberFormatException e) {
                        failed++;
                        addMessage(messages, "第 " + rowNo + " 行：分值需为正数");
                        continue;
                    }
                }
                String kpName = cellText(row, 10, formatter);
                rows.add(new ParsedRow(rowNo, type, stem.trim(),
                        options.isEmpty() ? null : JsonUtil.toJson(options),
                        answer, StringUtils.hasText(analysis) ? analysis : null,
                        difficulty, score, StringUtils.hasText(kpName) ? kpName.trim() : null));
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("Excel 文件读取失败：" + e.getMessage());
        }

        if (rows.isEmpty()) {
            return new ImportResult(0, failed, messages);
        }
        Long targetSubjectId = resolveImportSubject(subjectId, rows);
        if (subjectMapper.selectById(targetSubjectId) == null) {
            throw new BizException("科目不存在");
        }
        Map<String, Long> kpIndex = loadKpIndex(targetSubjectId);
        Long creatorId = SecurityUtils.currentId();
        int success = 0;
        for (ParsedRow row : rows) {
            Question question = new Question();
            question.setSubjectId(targetSubjectId);
            question.setKpId(row.kpName() == null ? null : kpIndex.get(row.kpName()));
            question.setType(row.type());
            question.setStem(row.stem());
            question.setOptions(row.options());
            question.setAnswer(row.answer());
            question.setAnalysis(row.analysis());
            question.setDifficulty(row.difficulty());
            question.setScore(row.score());
            question.setSource("IMPORT");
            question.setStatus(1);
            question.setUsedCount(0);
            question.setCreatorId(creatorId);
            try {
                questionMapper.insert(question);
                success++;
            } catch (Exception e) {
                failed++;
                addMessage(messages, "第 " + row.rowNo() + " 行：保存失败");
            }
        }
        return new ImportResult(success, failed, messages);
    }

    /**
     * 导出为与导入一致的表头，便于用户导出修改后再导回。
     */
    public byte[] export(Long subjectId) {
        List<Question> questions = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .eq(subjectId != null, Question::getSubjectId, subjectId)
                .orderByAsc(Question::getId));
        Map<Long, String> kpNames = kpNameMap(questions.stream()
                .map(Question::getKpId).filter(Objects::nonNull).collect(Collectors.toSet()));
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("题库");
            Row header = sheet.createRow(0);
            for (int i = 0; i < EXPORT_HEADERS.length; i++) {
                header.createCell(i).setCellValue(EXPORT_HEADERS[i]);
                sheet.setColumnWidth(i, 18 * 256);
            }
            int rowIndex = 1;
            for (Question question : questions) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(typeName(question.getType()));
                row.createCell(1).setCellValue(nullToEmpty(question.getStem()));
                Map<String, String> optionTexts = optionTexts(question.getOptions());
                row.createCell(2).setCellValue(optionTexts.getOrDefault("A", ""));
                row.createCell(3).setCellValue(optionTexts.getOrDefault("B", ""));
                row.createCell(4).setCellValue(optionTexts.getOrDefault("C", ""));
                row.createCell(5).setCellValue(optionTexts.getOrDefault("D", ""));
                row.createCell(6).setCellValue(nullToEmpty(question.getAnswer()));
                row.createCell(7).setCellValue(nullToEmpty(question.getAnalysis()));
                row.createCell(8).setCellValue((double) (question.getDifficulty() == null ? 3 : question.getDifficulty()));
                row.createCell(9).setCellValue(question.getScore() == null ? 0D : question.getScore().doubleValue());
                row.createCell(10).setCellValue(kpNames.getOrDefault(question.getKpId(), ""));
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException("题库导出失败：" + e.getMessage());
        }
    }

    /**
     * AI 命题。知识点名、科目名由后端补全，避免前端拼提示词上下文。
     */
    public Map<String, Object> aiGenerate(GenerateRequest request) {
        if (request == null || request.getSubjectId() == null) {
            throw new BizException("请选择科目");
        }
        Subject subject = subjectMapper.selectById(request.getSubjectId());
        if (subject == null) {
            throw new BizException("科目不存在");
        }
        String type = normalizeType(request.getType());
        if (type == null) {
            type = "SINGLE";
        }
        Long kpId = request.getKpId();
        String kpName = null;
        if (kpId != null) {
            KnowledgePoint kp = kpMapper.selectById(kpId);
            if (kp == null) {
                throw new BizException("知识点不存在");
            }
            kpName = kp.getName();
        }
        int count = request.getCount() == null || request.getCount() <= 0 ? 5 : request.getCount();
        double score = request.getScore() == null || request.getScore() <= 0 ? 2D : request.getScore();
        LlmService.GenResult result = llmService.generateQuestions(subject.getId(), subject.getName(),
                kpId, kpName, type, count, request.getDifficulty(), score, SecurityUtils.currentId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", result.items());
        data.put("fallback", result.fallback());
        data.put("model", llmService.modelName());
        return data;
    }

    /**
     * AI 草稿入库：统一打 AI 来源标记，知识点优先用请求上的 kpId，其次按名称在当前科目内匹配。
     */
    @Transactional
    public int aiSave(GenerateRequest request) {
        if (request == null || request.getSubjectId() == null) {
            throw new BizException("请选择科目");
        }
        Subject subject = subjectMapper.selectById(request.getSubjectId());
        if (subject == null) {
            throw new BizException("科目不存在");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BizException("没有可保存的题目");
        }
        Map<String, Long> kpIndex = loadKpIndex(subject.getId());
        Long creatorId = SecurityUtils.currentId();
        int saved = 0;
        for (QuestionForm item : request.getItems()) {
            if (item == null || !StringUtils.hasText(item.getStem())) {
                continue;
            }
            String type = normalizeType(item.getType());
            if (type == null) {
                type = "SINGLE";
            }
            Long kpId = request.getKpId();
            if (kpId == null && StringUtils.hasText(item.getKpName())) {
                kpId = kpIndex.get(item.getKpName().trim());
            }
            Question question = new Question();
            question.setSubjectId(subject.getId());
            question.setKpId(kpId);
            question.setType(type);
            question.setStem(item.getStem().trim());
            question.setOptions(serializeOptions(item.getOptions()));
            question.setAnswer(item.getAnswer());
            question.setAnalysis(item.getAnalysis());
            question.setDifficulty(item.getDifficulty() == null || item.getDifficulty() < 1 || item.getDifficulty() > 5
                    ? 3 : item.getDifficulty());
            BigDecimal score = item.getScore();
            if (score == null) {
                score = request.getScore() != null && request.getScore() > 0
                        ? BigDecimal.valueOf(request.getScore()) : BigDecimal.valueOf(2);
            }
            question.setScore(score);
            question.setSource("AI");
            question.setStatus(1);
            question.setUsedCount(0);
            question.setCreatorId(creatorId);
            questionMapper.insert(question);
            saved++;
        }
        return saved;
    }

    /**
     * 相似题检测。题干先做标点归一化再算二元组相似度，避免标点差异稀释命中率。
     */
    public List<SimilarQuestionVO> similar(QuestionForm form) {
        if (form == null || !StringUtils.hasText(form.getStem())) {
            throw new BizException("请输入题干");
        }
        if (form.getSubjectId() == null) {
            throw new BizException("请选择科目");
        }
        String target = LocalAiEngine.normalize(form.getStem());
        List<Question> candidates = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .select(Question::getId, Question::getStem)
                .eq(Question::getSubjectId, form.getSubjectId()));
        List<SimilarQuestionVO> result = new ArrayList<>();
        for (Question question : candidates) {
            if (!StringUtils.hasText(question.getStem())) {
                continue;
            }
            double score = LocalAiEngine.similarity(target, LocalAiEngine.normalize(question.getStem()));
            if (score >= 0.45) {
                SimilarQuestionVO vo = new SimilarQuestionVO();
                vo.setId(question.getId());
                vo.setStem(question.getStem());
                vo.setScore(Math.round(score * 100.0) / 100.0);
                result.add(vo);
            }
        }
        result.sort(Comparator.comparingDouble((SimilarQuestionVO vo) -> vo.getScore()).reversed());
        return result.size() > 5 ? new ArrayList<>(result.subList(0, 5)) : result;
    }

    /**
     * 题型中文名与代码互转，试卷模块也复用这两个方法，保证全站口径一致。
     */
    public static String typeName(String type) {
        if (type == null) {
            return "综合题";
        }
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "SINGLE" -> "单选题";
            case "MULTI" -> "多选题";
            case "JUDGE" -> "判断题";
            case "BLANK" -> "填空题";
            case "SHORT" -> "简答题";
            default -> "综合题";
        };
    }

    public static String normalizeType(String type) {
        if (!StringUtils.hasText(type)) {
            return null;
        }
        String value = type.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case "SINGLE", "单选", "单选题" -> "SINGLE";
            case "MULTI", "多选", "多选题" -> "MULTI";
            case "JUDGE", "判断", "判断题" -> "JUDGE";
            case "BLANK", "填空", "填空题" -> "BLANK";
            case "SHORT", "简答", "简答题" -> "SHORT";
            default -> null;
        };
    }

    private void applyForm(Question question, QuestionForm form) {
        if (form == null) {
            throw new BizException("请求参数不能为空");
        }
        if (form.getSubjectId() == null) {
            throw new BizException("请选择科目");
        }
        if (subjectMapper.selectById(form.getSubjectId()) == null) {
            throw new BizException("科目不存在");
        }
        if (form.getKpId() != null) {
            KnowledgePoint kp = kpMapper.selectById(form.getKpId());
            if (kp == null) {
                throw new BizException("知识点不存在");
            }
            if (!Objects.equals(kp.getSubjectId(), form.getSubjectId())) {
                throw new BizException("知识点不属于所选科目");
            }
        }
        String type = normalizeType(form.getType());
        if (type == null) {
            throw new BizException("题型无法识别");
        }
        if (!StringUtils.hasText(form.getStem())) {
            throw new BizException("题干不能为空");
        }
        int difficulty = form.getDifficulty() == null ? 3 : form.getDifficulty();
        if (difficulty < 1 || difficulty > 5) {
            throw new BizException("难度需在 1-5 之间");
        }
        BigDecimal score = form.getScore() == null ? BigDecimal.valueOf(2) : form.getScore();
        if (score.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException("分值不能为负数");
        }
        question.setSubjectId(form.getSubjectId());
        question.setKpId(form.getKpId());
        question.setType(type);
        question.setStem(form.getStem().trim());
        question.setOptions(serializeOptions(form.getOptions()));
        question.setAnswer(form.getAnswer());
        question.setAnalysis(form.getAnalysis());
        question.setDifficulty(difficulty);
        question.setScore(score);
    }

    /**
     * 选项既可能来自前端数组，也可能是 AI 草稿里的 JSON 文本，统一落库为 JSON 数组字符串。
     */
    private String serializeOptions(Object options) {
        if (options == null) {
            return null;
        }
        String json;
        if (options instanceof String text) {
            String value = text.trim();
            if (value.isEmpty()) {
                return null;
            }
            json = value;
        } else {
            json = JsonUtil.toJson(options);
        }
        if (!json.trim().startsWith("[")) {
            throw new BizException("选项格式不正确，应为 JSON 数组");
        }
        return json;
    }

    private Long resolveImportSubject(Long subjectId, List<ParsedRow> rows) {
        if (subjectId != null) {
            return subjectId;
        }
        List<String> kpNames = rows.stream().map(ParsedRow::kpName).filter(Objects::nonNull)
                .distinct().toList();
        if (!kpNames.isEmpty()) {
            List<KnowledgePoint> kps = kpMapper.selectList(new LambdaQueryWrapper<KnowledgePoint>()
                    .in(KnowledgePoint::getName, kpNames));
            Set<Long> subjectIds = kps.stream().map(KnowledgePoint::getSubjectId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (subjectIds.size() == 1) {
                return subjectIds.iterator().next();
            }
        }
        throw new BizException("请先选择导入的科目");
    }

    private Map<String, Long> loadKpIndex(Long subjectId) {
        Map<String, Long> index = new HashMap<>();
        for (KnowledgePoint kp : kpMapper.selectList(new LambdaQueryWrapper<KnowledgePoint>()
                .eq(KnowledgePoint::getSubjectId, subjectId))) {
            index.putIfAbsent(kp.getName(), kp.getId());
        }
        return index;
    }

    private List<QuestionVO> toVOList(List<Question> questions) {
        if (questions == null || questions.isEmpty()) {
            return List.of();
        }
        Map<Long, String> subjectNames = subjectNameMap(questions.stream()
                .map(Question::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, String> kpNames = kpNameMap(questions.stream()
                .map(Question::getKpId).filter(Objects::nonNull).collect(Collectors.toSet()));
        List<QuestionVO> result = new ArrayList<>(questions.size());
        for (Question question : questions) {
            result.add(toVO(question, subjectNames, kpNames));
        }
        return result;
    }

    private QuestionVO toVO(Question question, Map<Long, String> subjectNames, Map<Long, String> kpNames) {
        QuestionVO vo = new QuestionVO();
        vo.setId(question.getId());
        vo.setSubjectId(question.getSubjectId());
        vo.setSubjectName(subjectNames.get(question.getSubjectId()));
        vo.setKpId(question.getKpId());
        vo.setKpName(kpNames.get(question.getKpId()));
        vo.setType(question.getType());
        vo.setTypeName(typeName(question.getType()));
        vo.setStem(question.getStem());
        vo.setOptions(JsonUtil.toOptionList(question.getOptions()));
        vo.setAnswer(question.getAnswer());
        vo.setAnalysis(question.getAnalysis());
        vo.setDifficulty(question.getDifficulty());
        vo.setScore(question.getScore());
        vo.setSource(question.getSource());
        vo.setUsedCount(question.getUsedCount());
        vo.setCreatedAt(question.getCreatedAt());
        return vo;
    }

    private Map<Long, String> subjectNameMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (Subject subject : subjectMapper.selectBatchIds(ids)) {
            names.put(subject.getId(), subject.getName());
        }
        return names;
    }

    private Map<Long, String> kpNameMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>();
        for (KnowledgePoint kp : kpMapper.selectBatchIds(ids)) {
            names.put(kp.getId(), kp.getName());
        }
        return names;
    }

    private Map<String, String> optionTexts(String optionsJson) {
        Map<String, String> texts = new HashMap<>();
        for (Map<String, String> option : JsonUtil.toOptionList(optionsJson)) {
            texts.put(option.get("key"), option.get("text"));
        }
        return texts;
    }

    private String cellText(Row row, int column, DataFormatter formatter) {
        Cell cell = row.getCell(column, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        for (int column = 0; column < EXPORT_HEADERS.length; column++) {
            if (StringUtils.hasText(cellText(row, column, formatter))) {
                return false;
            }
        }
        return true;
    }

    private void addMessage(List<String> messages, String message) {
        if (messages.size() < MAX_IMPORT_MESSAGES) {
            messages.add(message);
        }
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 导入时暂存已通过校验的行，等科目确定后统一落库。 */
    private record ParsedRow(int rowNo, String type, String stem, String options, String answer,
                             String analysis, Integer difficulty, BigDecimal score, String kpName) {
    }
}
