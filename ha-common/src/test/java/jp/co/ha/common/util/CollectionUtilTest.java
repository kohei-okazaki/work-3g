package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.BaseCommonTest;

/**
 * {@linkplain CollectionUtil} のjUnit
 *
 * @version 1.0.0
 */
public class CollectionUtilTest extends BaseCommonTest {

    /**
     * リストに所定の件数以上の要素があるかを判定できることを確認する。
     *
     * @see CollectionUtil#existsCount
     */
    @Test
    public void existsCountTest() {
        {
            List<String> list = Arrays.asList("");
            int count = 1;
            assertTrue(CollectionUtil.existsCount(list, count));
        }
        {
            List<String> list = Arrays.asList("1", "2");
            int count = 1;
            assertFalse(CollectionUtil.existsCount(list, count));
        }
        {
            List<String> list = null;
            int count = 1;
            assertFalse(CollectionUtil.existsCount(list, count));
        }
    }

    /**
     * 未設定または要素のないリストが空と判定されることを確認する。
     *
     * @see CollectionUtil#isEmpty
     */
    @Test
    public void isEmptyTest() {
        {
            List<String> list = null;
            assertTrue(CollectionUtil.isEmpty(list));
        }
        {
            List<String> list = new ArrayList<>();
            assertTrue(CollectionUtil.isEmpty(list));
        }
        {
            List<String> list = Arrays.asList("1");
            assertFalse(CollectionUtil.isEmpty(list));
        }
        {
            List<String> list = Arrays.asList("1", "2");
            assertFalse(CollectionUtil.isEmpty(list));
        }
    }

    /**
     * 複数要素を持つ場合だけ複数件と判定されることを確認する。
     *
     * @see CollectionUtil#isMultiple
     */
    @Test
    public void isMultipleTest() {
        {
            List<String> list = null;
            assertFalse(CollectionUtil.isMultiple(list));
        }
        {
            List<String> list = new ArrayList<>();
            assertFalse(CollectionUtil.isMultiple(list));
        }
        {
            List<String> list = Arrays.asList("1");
            assertFalse(CollectionUtil.isMultiple(list));
        }
        {
            List<String> list = Arrays.asList("1", "2");
            assertTrue(CollectionUtil.isMultiple(list));
        }
    }

    /**
     * リストが要素を持つかどうかの判定を確認する。
     *
     * @see CollectionUtil#exists
     */
    @Test
    public void existsTest() {
        {
            List<String> list = null;
            assertFalse(CollectionUtil.exists(list));
        }
        {
            List<String> list = new ArrayList<>();
            assertFalse(CollectionUtil.exists(list));
        }
        {
            List<String> list = Arrays.asList("1");
            assertTrue(CollectionUtil.exists(list));
        }
    }
}
