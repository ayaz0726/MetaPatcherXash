#include <float>

native test_add(a, b);
native test_copy(const input[], output[], length);
native test_reference(&value);
native test_array(values[]);
native test_nested(value);
native test_many(a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p);
native test_style1_add(a, b);
native Float:test_style1_scale(Float:a, Float:b);
native test_style1_nested(value);
native test_style1_many(a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p);
native test_style1_noargs();
native test_style1_reference(&value);
native test_style1_name(const text[]);

public dynamic_calls()
{
    if (test_add(19, 23) != 42)
        return 1;
    new output[32];
    if (test_copy("pawn32", output, sizeof(output) - 1) != 6)
        return 2;
    if (output[0] != 'P' || output[5] != '2' || output[6])
        return 3;
    new byref = 31;
    if (test_reference(byref) != 31 || byref != 42)
        return 4;
    new values[] = { 1, 2, 3 };
    if (test_array(values) != 17 || values[0] != 11 || values[1] != 4 || values[2] != 2)
        return 5;
    if (test_nested(10) != 56)
        return 6;
    if (test_many(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16) != 159)
        return 7;
    return 42;
}

public missing_after_cleanup()
{
    return test_add(1, 2);
}
public style1_values()
{
    if (test_style1_add(19, 23) != 42)
        return 1;
    if (test_style1_add(cellmax, 0) != cellmax || test_style1_add(cellmin, 0) != cellmin)
        return 2;
    if (test_style1_scale(2.5, 3.0) != 7.5)
        return 3;
    if (test_style1_nested(10) != 56)
        return 4;
    if (test_style1_many(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16) != 159)
        return 5;
    if (test_style1_noargs() != 5488)
        return 6;
    return 42;
}

public style1_reference_supported()
{
    new value = 41;
    new untouched = 99;
    if (test_style1_reference(value) != 42 || value != 42 || untouched != 99)
        return 1;
    if (test_style1_name("zombie") != 5488)
        return 2;
    return 42;
}
