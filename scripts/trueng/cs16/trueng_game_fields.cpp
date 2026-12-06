// The pinned GameDLL, compiled with its real headers and compiler options,
// is the sole authority for its private C++ object layout.
#include "precompiled.h"
#include "../shared/trueng_game_fields.h"
#include <cstddef>
#include <cstdint>
#include <cstring>
#include <type_traits>

namespace
{
struct FieldRecord
{
	const char *className;
	const char *memberName;
	TruengGameFieldInfo info;
	int desktopOffset;
	int desktopElementSize;
	int desktopCount;
	int (*objectOffset)(CBaseEntity *);
};

template <typename T>
int ObjectOffset(CBaseEntity *entity)
{
	T *typed = dynamic_cast<T *>(entity);
	if (!typed) return -1;
	return static_cast<int>(reinterpret_cast<char *>(typed) - reinterpret_cast<char *>(entity));
}

int DesktopElementSize(int kind)
{
	switch (kind)
	{
	case TRUENG_FIELD_BOOLEAN:
	case TRUENG_FIELD_CHARACTER:
	case TRUENG_FIELD_STRING: return 1;
	case TRUENG_FIELD_SHORT: return 2;
	case TRUENG_FIELD_VECTOR: return 12;
	case TRUENG_FIELD_EHANDLE:
	case TRUENG_FIELD_FUNCTION: return 8;
	case TRUENG_FIELD_CLASS:
	case TRUENG_FIELD_STRUCTURE: return 0; // No guessed aggregate layout.
	default: return 4;
	}
}

template <typename T>
FieldRecord MakeField(const char *className, const char *memberName, int offset,
	int kind, int desktopOffset, int desktopCount, int isUnsigned,
	int (*objectOffset)(CBaseEntity *))
{
	using Element = typename std::remove_extent<T>::type;
	int elementSize = DesktopElementSize(kind);
	if (kind == TRUENG_FIELD_CLASSPTR || kind == TRUENG_FIELD_EDICT ||
		kind == TRUENG_FIELD_ENTVARS || kind == TRUENG_FIELD_POINTER || kind == TRUENG_FIELD_STRINGPTR)
		elementSize = sizeof(void *);
	else if (kind == TRUENG_FIELD_EHANDLE)
		elementSize = sizeof(EHANDLE);
	else if (kind == TRUENG_FIELD_FUNCTION)
		elementSize = sizeof(void (CBaseEntity::*)());
	else if (kind == TRUENG_FIELD_CLASS || kind == TRUENG_FIELD_STRUCTURE)
		elementSize = sizeof(Element);
	int actualCount = elementSize > 0 ? static_cast<int>(sizeof(T)) / elementSize : 0;
	int count = desktopCount > 0 ? (desktopCount < actualCount ? desktopCount : actualCount) :
		(std::extent<T>::value ? actualCount : 0);
	if (elementSize <= 0 || sizeof(T) % elementSize || (!count && sizeof(T) != static_cast<size_t>(elementSize)))
		kind = TRUENG_FIELD_NONE;
	return {className, memberName,
		{kind, offset, count, elementSize, isUnsigned},
		desktopOffset, DesktopElementSize(kind), desktopCount ? desktopCount : 1, objectOffset};
}

#define TRUENG_ENTITY_FIELD(name, type, member, kind, offset, count, unsign) \
	MakeField<decltype(type::member)>(name, #member, offsetof(type, member), kind, offset, count, unsign, &ObjectOffset<type>),
#define TRUENG_OBJECT_FIELD(name, type, member, kind, offset, count, unsign) \
	MakeField<decltype(type::member)>(name, #member, offsetof(type, member), kind, offset, count, unsign, nullptr),
#define TRUENG_ENTITY_FIELD_ALIAS(name, type, member, publicName, kind, offset, count, unsign) \
	MakeField<decltype(type::member)>(name, publicName, offsetof(type, member), kind, offset, count, unsign, &ObjectOffset<type>),
#define TRUENG_OBJECT_FIELD_ALIAS(name, type, member, publicName, kind, offset, count, unsign) \
	MakeField<decltype(type::member)>(name, publicName, offsetof(type, member), kind, offset, count, unsign, nullptr),
const FieldRecord fields[] = {
#include "trueng_game_fields.inc"
};
#undef TRUENG_OBJECT_FIELD
#undef TRUENG_ENTITY_FIELD
#undef TRUENG_OBJECT_FIELD_ALIAS
#undef TRUENG_ENTITY_FIELD_ALIAS

bool IsScalarBytes(int kind)
{
	return kind == TRUENG_FIELD_INTEGER || kind == TRUENG_FIELD_FLOAT ||
		kind == TRUENG_FIELD_BOOLEAN || kind == TRUENG_FIELD_CHARACTER ||
		kind == TRUENG_FIELD_SHORT || kind == TRUENG_FIELD_STRINGINT ||
		kind == TRUENG_FIELD_VECTOR || kind == TRUENG_FIELD_STRING;
}

// Translate a byte only within a field whose representation has equal-sized
// elements on desktop and this GameDLL. This also supports old packed boolean
// words, but only when all requested bytes remain contiguous in the real class.
bool TranslateScalarByte(CBaseEntity *entity, int desktopByte, int *nativeByte)
{
	bool found = false;
	int result = -1;
	for (const auto &field : fields)
	{
		if (!field.objectOffset || !IsScalarBytes(field.info.kind) ||
			field.desktopElementSize != field.info.elementSize ||
			desktopByte < field.desktopOffset)
			continue;
		int delta = desktopByte - field.desktopOffset;
		int nativeCount = field.info.count ? field.info.count : 1;
		if (delta >= field.desktopElementSize * field.desktopCount ||
			delta >= field.info.elementSize * nativeCount)
			continue;
		int objectOffset = field.objectOffset(entity);
		if (objectOffset < 0) continue;
		int candidate = objectOffset + field.info.offset + delta;
		if (found && result != candidate) return false;
		found = true;
		result = candidate;
	}
	if (found) *nativeByte = result;
	return found;
}
}

extern "C" __attribute__((visibility("default")))
int Trueng_AMXX_GetField_v1(const char *className, const char *memberName, TruengGameFieldInfo *out)
{
	if (!className || !memberName || !out) return 0;
	for (const auto &field : fields)
	{
		if (!std::strcmp(className, field.className) && !std::strcmp(memberName, field.memberName))
		{
			*out = field.info;
			return 1;
		}
	}
	return 0;
}

extern "C" __attribute__((visibility("default")))
int Trueng_AMXX_ResolveLegacyField_v1(edict_t *edict, int desktopOffset, int kind, int *out)
{
	if (!edict || edict->free || !edict->pvPrivateData || !out || desktopOffset < 0)
		return 0;
	auto entity = CBaseEntity::Instance(edict);
	if (!entity || entity->pev != &edict->v) return 0;

	if (IsScalarBytes(kind) && kind != TRUENG_FIELD_STRING)
	{
		int size = DesktopElementSize(kind);
		int first;
		if (!TranslateScalarByte(entity, desktopOffset, &first)) return 0;
		for (int byte = 1; byte < size; ++byte)
		{
			int translated;
			if (!TranslateScalarByte(entity, desktopOffset + byte, &translated) || translated != first + byte)
				return 0;
		}
		*out = first;
		return 1;
	}

	bool found = false;
	int result = -1;
	for (const auto &field : fields)
	{
		if (!field.objectOffset || field.info.kind != kind || field.desktopElementSize <= 0 ||
			desktopOffset < field.desktopOffset)
			continue;
		int delta = desktopOffset - field.desktopOffset;
		if (delta % field.desktopElementSize) continue;
		int element = delta / field.desktopElementSize;
		int nativeCount = field.info.count ? field.info.count : 1;
		if (element >= field.desktopCount || element >= nativeCount) continue;
		int objectOffset = field.objectOffset(entity);
		if (objectOffset < 0) continue;
		int candidate = objectOffset + field.info.offset + element * field.info.elementSize;
		if (found && candidate != result) return 0;
		result = candidate;
		found = true;
	}
	if (found) *out = result;
	return found ? 1 : 0;
}
