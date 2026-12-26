// Callers inside the "tests" extension: the e2e suite checks references, call hierarchy and
// deletion guards on them. The line numbers are pinned by tests/e2e/tools/test_find_references.py.

#Region Public

// Calls a common module of the extension itself.
Функция MathHelperSubtracts() Экспорт
	Возврат tests_MathHelper.Subtract(10, 3);
КонецФункции

// Calls a common module of the base configuration through its adopted copy.
Функция CallsBaseConfigCalcModule() Экспорт
	Возврат Calc.Add(2, 3);
КонецФункции

#EndRegion
