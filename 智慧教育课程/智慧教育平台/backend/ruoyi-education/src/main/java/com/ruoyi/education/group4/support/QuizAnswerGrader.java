package com.ruoyi.education.group4.support;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import com.ruoyi.education.group4.dto.activity.AnswerItem;

/**
 * 随堂客观题判分：把题库答案与学生提交值规范化后比较。
 * 支持演示种子 correct_index，以及第 3 组 choiceIndex / choiceIndices / correctBoolean。
 */
public final class QuizAnswerGrader
{
    private QuizAnswerGrader()
    {
    }

    public static Boolean grade(Object answerPayload, List<AnswerItem> studentAnswers)
    {
        String submitted = normalizeStudent(studentAnswers);
        if (submitted.isEmpty())
        {
            return Boolean.FALSE;
        }
        String expected = normalizeExpected(answerPayload);
        if (expected == null || expected.isEmpty())
        {
            return null;
        }
        return expected.equals(submitted);
    }

    private static String normalizeStudent(List<AnswerItem> studentAnswers)
    {
        if (studentAnswers == null || studentAnswers.isEmpty())
        {
            return "";
        }
        TreeSet<String> tokens = new TreeSet<>();
        for (AnswerItem item : studentAnswers)
        {
            if (item == null || item.getValue() == null)
            {
                continue;
            }
            Object value = item.getValue();
            if (value instanceof Collection<?> collection)
            {
                for (Object part : collection)
                {
                    addStudentToken(tokens, part);
                }
            }
            else
            {
                addStudentToken(tokens, value);
            }
        }
        return String.join("", tokens);
    }

    private static void addStudentToken(TreeSet<String> tokens, Object raw)
    {
        if (raw == null)
        {
            return;
        }
        String text = String.valueOf(raw).trim().toUpperCase(Locale.ROOT);
        if (text.isEmpty())
        {
            return;
        }
        if (text.matches("[A-Z]+"))
        {
            for (int i = 0; i < text.length(); i++)
            {
                tokens.add(String.valueOf(text.charAt(i)));
            }
            return;
        }
        if ("TRUE".equals(text) || "正确".equals(text) || "对".equals(text) || "T".equals(text) || "1".equals(text))
        {
            tokens.add("A");
            return;
        }
        if ("FALSE".equals(text) || "错误".equals(text) || "错".equals(text) || "F".equals(text) || "0".equals(text))
        {
            tokens.add("B");
            return;
        }
        if (text.matches("\\d+"))
        {
            tokens.add(indexToLetter(Integer.parseInt(text)));
        }
    }

    private static String normalizeExpected(Object answerPayload)
    {
        if (answerPayload == null)
        {
            return null;
        }
        if (answerPayload instanceof Map<?, ?> map)
        {
            if (map.containsKey("correct_index"))
            {
                return indexToLetter(asInt(map.get("correct_index")));
            }
            if (map.containsKey("choiceIndex"))
            {
                return indexToLetter(asInt(map.get("choiceIndex")));
            }
            if (map.containsKey("choiceIndices"))
            {
                return indicesToLetters(map.get("choiceIndices"));
            }
            if (map.containsKey("correctBoolean"))
            {
                Boolean value = asBoolean(map.get("correctBoolean"));
                if (value == null)
                {
                    return null;
                }
                return value ? "A" : "B";
            }
            if (map.containsKey("correctOption"))
            {
                return normalizeStudent(List.of(item(map.get("correctOption"))));
            }
            if (map.containsKey("value"))
            {
                return normalizeExpected(map.get("value"));
            }
            return null;
        }
        if (answerPayload instanceof Number number)
        {
            return indexToLetter(number.intValue());
        }
        if (answerPayload instanceof Boolean bool)
        {
            return bool ? "A" : "B";
        }
        if (answerPayload instanceof Collection<?> collection)
        {
            return indicesToLetters(collection);
        }
        return normalizeStudent(List.of(item(answerPayload)));
    }

    private static AnswerItem item(Object value)
    {
        AnswerItem answerItem = new AnswerItem();
        answerItem.setValue(value);
        return answerItem;
    }

    private static String indicesToLetters(Object raw)
    {
        List<Integer> indices = new ArrayList<>();
        if (raw instanceof Collection<?> collection)
        {
            for (Object part : collection)
            {
                indices.add(asInt(part));
            }
        }
        else if (raw != null && raw.getClass().isArray())
        {
            int length = java.lang.reflect.Array.getLength(raw);
            for (int i = 0; i < length; i++)
            {
                indices.add(asInt(java.lang.reflect.Array.get(raw, i)));
            }
        }
        else
        {
            indices.add(asInt(raw));
        }
        TreeSet<String> letters = new TreeSet<>();
        for (Integer index : indices)
        {
            if (index != null && index >= 0)
            {
                letters.add(indexToLetter(index));
            }
        }
        return String.join("", letters);
    }

    private static String indexToLetter(int index)
    {
        if (index < 0 || index > 25)
        {
            return "";
        }
        return String.valueOf((char) ('A' + index));
    }

    private static int asInt(Object raw)
    {
        if (raw instanceof Number number)
        {
            return number.intValue();
        }
        return Integer.parseInt(String.valueOf(raw).trim());
    }

    private static Boolean asBoolean(Object raw)
    {
        if (raw instanceof Boolean bool)
        {
            return bool;
        }
        if (raw == null)
        {
            return null;
        }
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(text) || "1".equals(text) || "yes".equals(text))
        {
            return Boolean.TRUE;
        }
        if ("false".equals(text) || "0".equals(text) || "no".equals(text))
        {
            return Boolean.FALSE;
        }
        return null;
    }
}
