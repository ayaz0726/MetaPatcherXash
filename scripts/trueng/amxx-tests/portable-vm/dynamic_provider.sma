#include <amxmodx>

native test_nested(value);
native test_style1_nested(value);

public plugin_natives()
{
    register_native("test_add", "handle_add");
    register_native("test_copy", "handle_copy");
    register_native("test_reference", "handle_reference");
    register_native("test_array", "handle_array");
    register_native("test_nested", "handle_nested");
    register_native("test_many", "handle_many");
    register_native("test_style1_add", "handle_style1_add", 1);
    register_native("test_style1_scale", "handle_style1_scale", 1);
    register_native("test_style1_nested", "handle_style1_nested", 1);
    register_native("test_style1_many", "handle_style1_many", 1);
    register_native("test_style1_noargs", "handle_style1_noargs", 1);
    register_native("test_style1_reference", "handle_style1_reference", 1);
    register_native("test_style1_name", "handle_style1_name", 1);
    return 13;
}

public handle_add(plugin, count)
{
    return plugin == 1 && count == 2 ? get_param(1) + get_param(2) : -1;
}

public handle_copy(plugin, count)
{
    new buffer[32];
    get_string(1, buffer, charsmax(buffer));
    buffer[0] = 'P';
    return set_string(2, buffer, get_param(3));
}

public handle_reference(plugin, count)
{
    new value = get_param_byref(1);
    set_param_byref(1, value + 11);
    return value;
}

public handle_array(plugin, count)
{
    new values[3];
    get_array(1, values, 3);
    values[0] += 10;
    values[1] *= 2;
    values[2] -= 1;
    set_array(1, values, 3);
    return values[0] + values[1] + values[2];
}

public handle_nested(plugin, count)
{
    new value = get_param(1);
    if (!value)
        return 1;
    new inner = value == 3 ? test_style1_nested(value - 1) : test_nested(value - 1);
    return inner + get_param(1);
}

public handle_many(plugin, count)
{
    new total;
    for (new i = 1; i <= count; i++)
        total += get_param(i);
    // The nested call must save/restore all 17 cells, including params[0].
    total += test_nested(3);
    return total + get_param(16);
}

public handle_style1_add(left, right)
{
    return left + right;
}

public Float:handle_style1_scale(Float:left, Float:right)
{
    return left * right;
}

public handle_style1_nested(value)
{
    if (!value)
        return 1;
    new inner = value == 5 ? test_nested(value - 1) : test_style1_nested(value - 1);
    return inner + value;
}

public handle_style1_many(a, b, c, d, e, f, g, h, i, j, k, l, m, n, o, p)
{
    new total = a + b + c + d + e + f + g + h + i + j + k + l + m + n + o + p;
    total += test_nested(3);
    return total + p;
}

public handle_style1_noargs()
{
    return 5488;
}

public handle_style1_reference(&value)
{
    param_convert(1);
    value += 1;
    return value;
}

public handle_style1_name(const text[])
{
    param_convert(1);
    return text[0] == 'z' && text[1] == 'o' && text[2] == 'm' && text[3] == 'b' && text[4] == 'i' && text[5] == 'e' && text[6] == 0 ? 5488 : -1;
}

public reject_unknown_style()
{
    return register_native("not_supported", "handle_add", 2);
}

public reject_convert()
{
    return param_convert(1);
}
