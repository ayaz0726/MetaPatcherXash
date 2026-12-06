#include <cassert>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <vector>
using vec_t = float; // extdll.h's public scalar prerequisite for vector.h.
#include "vector.h"
#include "portable_trampoline.h"

class Hook
{
public:
    int number;
    void *nested = nullptr;
};

static int Nested(Hook *hook, void *object, int argument)
{
    assert(object != nullptr);
    const int saved = hook->number;
    int result = saved + argument;
    if (hook->nested)
        result += reinterpret_cast<int (*)(void *, int)>(hook->nested)(object, argument + 1);
    assert(hook->number == saved);
    return result;
}

static Vector VectorReturn(Hook *hook, void *object, Vector argument, float scale)
{
    assert(object != nullptr);
    return Vector(argument.x * scale + hook->number, argument.y * scale, argument.z * scale);
}

static bool Mixed(Hook *hook, void *object, float a, int b, short c, bool d, const char *text)
{
    return hook->number == 7 && object == hook && a == 1.25f && b == 42 && c == -9 && d && !std::strcmp(text, "typed");
}

int main()
{
    Hook first{7}, second{19};
    auto nested1 = TruengHamThunks<Nested>::Allocate(&first);
    auto nested2 = TruengHamThunks<Nested>::Allocate(&second);
    assert(nested1.entry && nested2.entry && nested1.entry != nested2.entry);
    first.nested = nested2.entry;
    assert(reinterpret_cast<int (*)(void *, int)>(nested1.entry)(&first, 3) == 33);
    nested1.release(nested1.slot);
    nested2.release(nested2.slot);
    first.nested = nullptr;

    auto vector = TruengHamThunks<VectorReturn>::Allocate(&first);
    Vector result = reinterpret_cast<Vector (*)(void *, Vector, float)>(vector.entry)(&first, Vector(2, 3, 4), 2);
    assert(result.x == 11 && result.y == 6 && result.z == 8);
    vector.release(vector.slot);
    auto mixed = TruengHamThunks<Mixed>::Allocate(&first);
    assert(reinterpret_cast<bool (*)(void *, float, int, short, bool, const char *)>(mixed.entry)(&first, 1.25f, 42, -9, true, "typed"));
    mixed.release(mixed.slot);

    std::vector<TruengHamTrampoline> pool;
    for (std::size_t i = 0; i < TruengHamThunks<Nested>::Capacity; ++i) {
        auto slot = TruengHamThunks<Nested>::Allocate(&first);
        assert(slot.entry && slot.slot == i);
        assert(reinterpret_cast<int (*)(void *, int)>(slot.entry)(&first, static_cast<int>(i)) == 7 + static_cast<int>(i));
        pool.push_back(slot);
    }
    assert(TruengHamThunks<Nested>::Allocate(&second).entry == nullptr);
    const auto reusable = pool[37];
    reusable.release(reusable.slot);
    auto reused = TruengHamThunks<Nested>::Allocate(&second);
    assert(reused.slot == reusable.slot && reused.entry == reusable.entry);
    assert(reinterpret_cast<int (*)(void *, int)>(reused.entry)(&second, 5) == 24);
    for (auto slot : pool) slot.release(slot.slot);
    std::puts("HAM typed thunks: nested contexts, real SDK Vector, mixed arguments, 256 slots, capacity and reuse passed.");
}
