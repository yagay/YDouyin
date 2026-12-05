package com.yagay.ydouyin;
public final class CacheBudgetTest {
    private static int n;
    private static void check(boolean b){if(!b)throw new AssertionError(++n);n++;}
    public static void main(String[] args){
        check(CacheBudget.valid(0));check(CacheBudget.valid(102400));check(!CacheBudget.valid(-1));check(!CacheBudget.valid(102401));
        check(!CacheBudget.exceeded(null,1));check(!CacheBudget.exceeded(-1L,1));check(!CacheBudget.exceeded(Long.MAX_VALUE,0));
        check(!CacheBudget.exceeded(1048575L,1));check(CacheBudget.exceeded(1048576L,1));check(CacheBudget.exceeded(102400L*1048576,102400));
        check(CacheBudget.display(null,1).contains("暂无统计"));check(CacheBudget.display(1048576L,1).contains("已达到"));check(CacheBudget.display(0L,0).equals("关闭"));
        System.out.println(n+" cache advisory checks passed");
    }
}
