#include <core>
#include <float>

native host_value(value);
native host_string(text[], length);
native host_error();
native host_sleep();

new g_counter;

public compiler_cell_limits()
{
    return cellbits == 32 && cellmax == 2147483647 && cellmin == -2147483648;
}

factorial(n)
{
    return n <= 1 ? 1 : n * factorial(n - 1);
}

public control_flow(n)
{
    new sum;
    for (new i = 0; i < n; i++)
    {
        switch (i % 4)
        {
            case 0: sum += 3;
            case 1: sum += 5;
            case 2: sum -= 2;
            default: sum += 7;
        }
    }
    return factorial(6) + sum;
}

public native_call(n)
{
    return host_value(n);
}

public string_reference()
{
    new text[32] = "ordinary 32-bit Pawn";
    new result = host_string(text, sizeof(text));
    return result == 20 && text[0] == 'O' && text[19] == 'n';
}

public float_math(n)
{
    new Float:x = float(n);
    new Float:y = ((x * 1.5) + 2.25 - 0.75) / 2.0;
    return floatround(y * 100.0, floatround_round) + floatcmp(y, 2.0);
}

public raise_error()
{
    host_error();
    return 99;
}

public sleep_then_continue()
{
    new result = host_sleep();
    return result + 7;
}

public increment_global()
{
    return ++g_counter;
}

public core_api()
{
    new total;
    for (new i = 0; i < 1000; i++)
    {
        new sample = random(37);
        if (sample < 0 || sample >= 37)
            return -1;
        if (random(0) < 0)
            return -2;
        total += sample;
    }
    return clamp(min(42, 9) + max(6, 2), 10, 20) == 15 && total > 0;
}

public arithmetic_edges(maximum)
{
    new value = maximum;
    value++;
    if (value != -2147483648 || -value != -2147483648)
        return 0;
    value--;
    if (value != maximum || value + 1 != -2147483648)
        return 0;
    value = 0x40000000;
    value *= 4;
    if (value != 0)
        return 0;
    value = -1;
    if ((value << 1) != -2 || (value >>> 1) != maximum || (value >> 1) != -1)
        return 0;
    return 1;
}

public divide(a, b)
{
    return a / b;
}

public modulus(a, b)
{
    return a % b;
}
