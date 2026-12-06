// Versioned C ABI between the bundled GameDLL and AMXX. Numeric field kinds
// intentionally match AMXX 1.10's FieldType; no C++ object crosses this ABI.
#ifndef TRUENG_GAME_FIELDS_H
#define TRUENG_GAME_FIELDS_H

#include <stdint.h>

struct TruengGameFieldInfo
{
	int32_t kind;
	int32_t offset;
	int32_t count;
	int32_t elementSize;
	int32_t isUnsigned;
};

enum TruengGameFieldKind
{
	TRUENG_FIELD_NONE,
	TRUENG_FIELD_FLOAT,
	TRUENG_FIELD_STRINGINT,
	TRUENG_FIELD_STRINGPTR,
	TRUENG_FIELD_STRING,
	TRUENG_FIELD_CLASSPTR,
	TRUENG_FIELD_CLASS,
	TRUENG_FIELD_STRUCTURE,
	TRUENG_FIELD_EHANDLE,
	TRUENG_FIELD_ENTVARS,
	TRUENG_FIELD_EDICT,
	TRUENG_FIELD_VECTOR,
	TRUENG_FIELD_POINTER,
	TRUENG_FIELD_INTEGER,
	TRUENG_FIELD_FUNCTION,
	TRUENG_FIELD_BOOLEAN,
	TRUENG_FIELD_SHORT,
	TRUENG_FIELD_CHARACTER,
};

#endif
