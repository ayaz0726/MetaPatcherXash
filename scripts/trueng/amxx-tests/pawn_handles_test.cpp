// Host regression test for the 32-bit Pawn / native-pointer handle boundary.
// Build with PawnHandles.cpp, PAWN_CELL_SIZE=32, HAVE_STDINT_H and the amxmodx include directory.
#include "PawnHandles.h"
#include <cassert>
#include <cstdio>
#include <cstdint>
#include <type_traits>

static int closedResources;

struct LateManagerCleanup
{
	~LateManagerCleanup()
	{
		// Model cleanup from another translation unit's global manager.
		g_PawnHandles.RemoveKind(PawnHandleKind::CvarHook);
		g_PawnHandles.RemovePointer(this, PawnHandleKind::ArrayString);
		g_PawnHandles.RemoveLifetime(this);
		g_PawnHandles.Clear();
	}
};

static LateManagerCleanup lateManagerCleanup;

struct Resource
{
	FILE *file = std::tmpfile();
	~Resource()
	{
		assert(file);
		std::fclose(file);
		++closedResources;
	}
};

static void CloseResource(void *pointer)
{
	delete static_cast<Resource *>(pointer);
}

int main()
{
	static_assert(sizeof(cell) == 4, "This test must use standard 32-bit Pawn cells");
	static_assert(std::is_trivially_destructible<PawnHandleRegistry>::value,
		"Registry cleanup must not depend on global destructor order");
	AMX firstOwner{};
	AMX secondOwner{};
	int cvar = 7;

	// Host pointers, including addresses above 4 GiB, round-trip without narrowing.
	cell cvarHandle = g_PawnHandles.FindOrCreate(&cvar, PawnHandleKind::Cvar);
	assert(cvarHandle > 0);
	assert(g_PawnHandles.Find(cvarHandle, PawnHandleKind::Cvar) == &cvar);
	assert(g_PawnHandles.FindOrCreate(&cvar, PawnHandleKind::Cvar) == cvarHandle);
	assert(!g_PawnHandles.Find(cvarHandle, PawnHandleKind::File));
	assert(!g_PawnHandles.Find(0, PawnHandleKind::Cvar));
	assert(!g_PawnHandles.Find(-1, PawnHandleKind::Cvar));

	auto file = new Resource;
	assert(file->file);
	cell fileHandle = g_PawnHandles.Create(file, PawnHandleKind::File, &firstOwner, CloseResource);
	assert(fileHandle > 0);
	auto found = static_cast<Resource *>(g_PawnHandles.Find(fileHandle, PawnHandleKind::File));
	assert(found == file);
	assert(std::fputs("pointer-width round trip", found->file) >= 0);
	assert(!g_PawnHandles.Remove(fileHandle, PawnHandleKind::Directory));
	assert(!g_PawnHandles.Remove(fileHandle, PawnHandleKind::File, &secondOwner));
	assert(g_PawnHandles.Remove(fileHandle, PawnHandleKind::File, &firstOwner));
	assert(closedResources == 1);
	assert(!g_PawnHandles.Find(fileHandle, PawnHandleKind::File));
	assert(!g_PawnHandles.Remove(fileHandle, PawnHandleKind::File));

	// Closing and reopening must never make an old cell refer to a new resource.
	cell nextFile = g_PawnHandles.Create(new Resource, PawnHandleKind::File, &firstOwner, CloseResource);
	cell otherFile = g_PawnHandles.Create(new Resource, PawnHandleKind::File, &secondOwner, CloseResource);
	assert(nextFile != fileHandle && nextFile > 0 && otherFile > 0);
	cell trace = g_PawnHandles.FindOrCreate(&cvar, PawnHandleKind::DebugTrace, &firstOwner);
	assert(g_PawnHandles.Find(trace, PawnHandleKind::DebugTrace, &firstOwner) == &cvar);
	assert(!g_PawnHandles.Find(trace, PawnHandleKind::DebugTrace, &secondOwner));
	g_PawnHandles.RemoveOwnerKind(&firstOwner, PawnHandleKind::DebugTrace);
	assert(!g_PawnHandles.Find(trace, PawnHandleKind::DebugTrace));
	assert(g_PawnHandles.Find(nextFile, PawnHandleKind::File));
	g_PawnHandles.RemoveOwner(&firstOwner);
	assert(closedResources == 2);
	assert(!g_PawnHandles.Find(nextFile, PawnHandleKind::File));
	assert(g_PawnHandles.Find(otherFile, PawnHandleKind::File));
	assert(g_PawnHandles.Find(cvarHandle, PawnHandleKind::Cvar) == &cvar);

	// Borrowed references are invalidated with their containing object's lifetime.
	int container;
	cell borrowedTrace = g_PawnHandles.Create(&cvar, PawnHandleKind::TraceResult, nullptr, nullptr, &container);
	assert(g_PawnHandles.FindAccessible(borrowedTrace, PawnHandleKind::TraceResult, &firstOwner) == &cvar);
	assert(g_PawnHandles.FindAccessible(borrowedTrace, PawnHandleKind::TraceResult, &secondOwner) == &cvar);
	assert(!g_PawnHandles.FindAccessible(borrowedTrace, PawnHandleKind::KeyValue, &firstOwner));
	assert(!g_PawnHandles.Remove(borrowedTrace, PawnHandleKind::TraceResult, &firstOwner));
	assert(!g_PawnHandles.FindAccessible(otherFile, PawnHandleKind::File, &firstOwner));
	cell reference = g_PawnHandles.FindOrCreate(&cvar, PawnHandleKind::ArrayString, nullptr, &container);
	g_PawnHandles.RemoveLifetime(&container);
	assert(!g_PawnHandles.FindAccessible(borrowedTrace, PawnHandleKind::TraceResult, &firstOwner));
	assert(!g_PawnHandles.Find(reference, PawnHandleKind::ArrayString));
	assert(g_PawnHandles.Find(cvarHandle, PawnHandleKind::Cvar));
	g_PawnHandles.RemovePointer(&cvar, PawnHandleKind::Cvar);
	assert(!g_PawnHandles.Find(cvarHandle, PawnHandleKind::Cvar));

	g_PawnHandles.Clear();
	assert(closedResources == 3);
	assert(!g_PawnHandles.Find(otherFile, PawnHandleKind::File));
	cell afterMapChange = g_PawnHandles.FindOrCreate(&cvar, PawnHandleKind::Cvar);
	assert(afterMapChange > reference);
	assert(!g_PawnHandles.Find(cvarHandle, PawnHandleKind::Cvar));
	g_PawnHandles.RemoveKind(PawnHandleKind::Cvar);
	assert(!g_PawnHandles.Find(afterMapChange, PawnHandleKind::Cvar));
	g_PawnHandles.Clear();
	std::puts("Pawn handle lifecycle, type, ownership and stale-ID checks passed.");
}
