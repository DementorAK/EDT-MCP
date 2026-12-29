// Replaces personal data of an infobase with numbered texts, by the rules AIDA MCP passes. It is started with
// /Execute, is not kept in the infobase and does nothing without a job.

#Region Public

// Nobody else may work in the infobase, and the external code must be trusted by the user.
Procedure Begin() Export
	If SafeMode() <> False Then
		Raise "The data processor runs in safe mode, so it cannot change data.";
	EndIf;
	SetPrivilegedMode(True);
	SetExclusiveMode(True);
EndProcedure

// Changes one object. Every rule that has no field in this infobase is reported.
//
// Parameters:
//  Item - Structure - name: the full name of the object; rules: its rules
//
// Returns:
//  Structure - Changed, Merged, Missing, Control
//
Function Change(Item) Export
	SetPrivilegedMode(True);
	Result = New Structure("Changed, Merged, Missing, Control", 0, 0, New Array, Undefined);
	Meta = Metadata.FindByFullName(Item.name);
	If Meta = Undefined Then
		Result.Missing.Add(Item.name);
		Return Result;
	EndIf;
	Kind = Left(Item.name, StrFind(Item.name, ".") - 1);
	Rules = Rules(Meta, Kind, Item, Result);
	If Rules.Count() = 0 Then
		Return Result;
	EndIf;
	If Kind = "Constant" Then
		ChangeConstant(Meta, Rules, Result);
	ElsIf Kind = "InformationRegister"
		And Meta.WriteMode = Metadata.ObjectProperties.RegisterWriteMode.Independent Then
		ChangeRegister(Meta, Rules, Result);
	ElsIf StrFind(Kind, "Register") > 0 Then
		ChangeByRecorder(Meta, Rules, Result);
	Else
		ChangeObjects(Meta, Item.name, Rules, Result);
	EndIf;
	Return Result;
EndFunction

// Removes the old values from the service data the user agreed to clear. The event log is cleared by the Designer:
// the platform refuses to do it from code for a log in the usual format.
Procedure Finish(Job) Export
	SetPrivilegedMode(True);
	DataHistory.UpdateHistory();
	For Each Item In Job.objects Do
		Meta = Metadata.FindByFullName(Item.name);
		If Meta <> Undefined And HasHistory(Item.name) Then
			DataHistory.DeleteVersions(Meta);
		EndIf;
	EndDo;
	If Job.clearExchange Then
		ClearExchange();
	EndIf;
	// The index of the full-text search keeps the old words until it is built again.
	FullTextSearch.ClearIndex();
EndProcedure

// Compares the references AIDA MCP remembered with their texts now. It changes nothing.
//
// Parameters:
//  Items - Array of Structure - object, ref, field, value
//
// Returns:
//  String - the full name of the first object with another text, or an empty string. The text itself is not returned:
//           it may be real data.
//
Function Differs(Items) Export
	If SafeMode() <> False Then
		Raise "The data processor runs in safe mode, so it cannot read the control references.";
	EndIf;
	SetPrivilegedMode(True);
	For Each Item In Items Do
		If Not Same(Item) Then
			Return Item.object;
		EndIf;
	EndDo;
	Return "";
EndFunction

// Takes one reference of each type for an infobase the user has anonymized with other means. It changes nothing.
//
// Parameters:
//  Items - Array of Structure - object, fields: the names of its text fields, in the order to try them
//
// Returns:
//  Array of Structure - object, ref, field, value
//
Function Collect(Items) Export
	If SafeMode() <> False Then
		Raise "The data processor runs in safe mode, so it cannot read the control references.";
	EndIf;
	SetPrivilegedMode(True);
	Result = New Array;
	For Each Item In Items Do
		For Each Name In Item.fields Do
			Found = Example(Item.object, Name);
			If Found <> Undefined Then
				Result.Add(Found);
				Break;
			EndIf;
		EndDo;
	EndDo;
	Return Result;
EndFunction

#EndRegion

#Region Private

Function Manager(Meta)
	If Metadata.InformationRegisters.Contains(Meta) Then
		Return InformationRegisters[Meta.Name];
	ElsIf Metadata.AccumulationRegisters.Contains(Meta) Then
		Return AccumulationRegisters[Meta.Name];
	ElsIf Metadata.AccountingRegisters.Contains(Meta) Then
		Return AccountingRegisters[Meta.Name];
	EndIf;
	Return CalculationRegisters[Meta.Name];
EndFunction

Function HasHistory(Name)
	Return StrFind(Name, "AccumulationRegister.") <> 1 And StrFind(Name, "AccountingRegister.") <> 1
		And StrFind(Name, "CalculationRegister.") <> 1;
EndFunction

#Region Rules

// The rules with the types of their fields. A rule for a field this infobase does not have is left out.
Function Rules(Meta, Kind, Item, Result)
	Rules = New Array;
	For Each Source In Item.rules Do
		Rule = New Structure("Key, Section, Name, Action, Template, NumberSection, NumberOf, Type, Dimension",
			Source.key, "", Source.key, Source.action, "", "", "", Undefined, False);
		Source.Property("template", Rule.Template);
		Source.Property("numberOf", Rule.NumberOf);
		If Rule.Action = "delete" Then
			Rules.Add(Rule);
			Continue;
		EndIf;
		SplitKey(Rule.Key, Rule.Section, Rule.Name);
		If ValueIsFilled(Rule.NumberOf) Then
			SplitKey(Rule.NumberOf, Rule.NumberSection, Rule.NumberOf);
			If Field(Meta, Kind, Rule.NumberSection, Rule.NumberOf) = Undefined Then
				Rule.NumberOf = "";
			EndIf;
		EndIf;
		Found = Field(Meta, Kind, Rule.Section, Rule.Name);
		If Found = Undefined Then
			Result.Missing.Add(Item.name + "." + Rule.Key);
			Continue;
		EndIf;
		Rule.Type = Found.Type;
		Rule.Dimension = Found.Dimension;
		Rules.Add(Rule);
	EndDo;
	Return Rules;
EndFunction

Procedure SplitKey(Key, Section, Name)
	Point = StrFind(Key, ".");
	If Point > 0 Then
		Section = Left(Key, Point - 1);
		Name = Mid(Key, Point + 1);
	EndIf;
EndProcedure

Function Field(Meta, Kind, Section, Name)
	Owner = Meta;
	If Section <> "" Then
		Owner = Meta.TabularSections.Find(Section);
		If Owner = Undefined Then
			Return Undefined;
		EndIf;
	ElsIf Kind = "Constant" Then
		Return New Structure("Type, Dimension", Meta.Type, False);
	ElsIf StrFind(Kind, "Register") > 0 Then
		Member = Meta.Dimensions.Find(Name);
		If Member <> Undefined Then
			Return New Structure("Type, Dimension", Member.Type, True);
		EndIf;
		Member = Meta.Resources.Find(Name);
		If Member <> Undefined Then
			Return New Structure("Type, Dimension", Member.Type, False);
		EndIf;
	ElsIf Name = "Description" Then
		Return New Structure("Type, Dimension", Meta.StandardAttributes.Description.Type, False);
	ElsIf Kind = "Task" Then
		Member = Meta.AddressingAttributes.Find(Name);
		If Member <> Undefined Then
			Return New Structure("Type, Dimension", Member.Type, False);
		EndIf;
	EndIf;
	Member = Owner.Attributes.Find(Name);
	Return ?(Member = Undefined, Undefined, New Structure("Type, Dimension", Member.Type, False));
EndFunction

#EndRegion

#Region Values

// Applies the rules to one row and tells whether something has changed. An empty text stays empty, and a value
// of another type than text is not touched by a template: a reference leads to an object with its own rules.
Function Apply(Row, Header, Rules, Section, OwnNumber, Numbers)
	Changed = False;
	For Each Rule In Rules Do
		If Rule.Section <> Section Then
			Continue;
		EndIf;
		Old = Row[Rule.Name];
		If Old = Undefined Or Old = Null Then
			Continue;
		EndIf;
		If Rule.Action = "clear" Then
			Fresh = Rule.Type.AdjustValue(Undefined);
			If TypeOf(Old) = Type("ValueStorage") Then
				Fresh = New ValueStorage(Undefined);
			EndIf;
		ElsIf TypeOf(Old) = Type("String") And Not IsBlankString(Old) Then
			Number = OwnNumber;
			If ValueIsFilled(Rule.NumberOf) Then
				Source = ?(Rule.NumberSection = "", Header, Row);
				Number = NumberOf(Source[Rule.NumberOf], OwnNumber, Numbers);
			EndIf;
			Fresh = WithNumber(Rule.Template, Number, Rule.Type.StringQualifiers.Length);
		Else
			Continue;
		EndIf;
		If Fresh <> Old Then
			Row[Rule.Name] = Fresh;
			Changed = True;
		EndIf;
	EndDo;
	Return Changed;
EndFunction

// The text with the digits of the number in place of the # characters. A number with more digits makes the text
// longer when the field has room, and otherwise loses its first digits.
Function WithNumber(Template, Number, Length)
	Places = StrOccurrenceCount(Template, "#");
	Digits = Format(Number, "NZ=0; NG=0");
	While StrLen(Digits) < Places Do
		Digits = "0" + Digits;
	EndDo;
	Extra = StrLen(Digits) - Places;
	If Extra > 0 And Length > 0 And StrLen(Template) + Extra > Length Then
		Digits = Right(Digits, Places);
		Extra = 0;
	EndIf;
	Text = "";
	Position = 1;
	For Index = 1 To StrLen(Template) Do
		Char = Mid(Template, Index, 1);
		If Char = "#" Then
			Size = ?(Position = 1, 1 + Extra, 1);
			Char = Mid(Digits, Position, Size);
			Position = Position + Size;
		EndIf;
		Text = Text + Char;
	EndDo;
	Return Text;
EndFunction

// The number of an object is its place among the references of its table, so every register gets the same one.
Function NumberOf(Value, OwnNumber, Numbers)
	Meta = Metadata.FindByType(TypeOf(Value));
	If Meta = Undefined Or Not IsReference(Meta) Then
		Return OwnNumber;
	EndIf;
	Name = Meta.FullName();
	Known = Numbers[Name];
	If Known = Undefined Then
		Known = New Map;
		Number = 0;
		Selection = References(Name);
		While Selection.Next() Do
			Number = Number + 1;
			Known.Insert(Selection.Ref, Number);
		EndDo;
		Numbers.Insert(Name, Known);
	EndIf;
	Number = Known[Value];
	Return ?(Number = Undefined, OwnNumber, Number);
EndFunction

Function IsReference(Meta)
	Return Metadata.Catalogs.Contains(Meta) Or Metadata.Documents.Contains(Meta)
		Or Metadata.ChartsOfCharacteristicTypes.Contains(Meta) Or Metadata.ExchangePlans.Contains(Meta)
		Or Metadata.BusinessProcesses.Contains(Meta) Or Metadata.Tasks.Contains(Meta);
EndFunction

Function References(Name)
	Query = New Query("SELECT T.Ref AS Ref FROM " + Name + " AS T ORDER BY T.Ref");
	Return Query.Execute().Select();
EndFunction

#EndRegion

#Region Writing

Function BatchSize()
	Return 500;
EndFunction

// Neither the checks of the configuration nor the registration for exchange may run for such a write.
Procedure WriteQuietly(Object)
	Object.DataExchange.Load = True;
	Object.DataExchange.Recipients.AutoFill = False;
	Object.Write();
EndProcedure

Procedure ChangeConstant(Meta, Rules, Result)
	Value = Constants[Meta.Name].CreateValueManager();
	Value.Read();
	Row = New Structure(Meta.Name, Value.Value);
	If Apply(Row, Row, Rules, "", 1, New Map) Then
		Value.Value = Row[Meta.Name];
		WriteQuietly(Value);
		Result.Changed = 1;
	EndIf;
EndProcedure

Procedure ChangeObjects(Meta, Name, Rules, Result)
	Sections = New Map;
	For Each Rule In Rules Do
		If Rule.Section <> "" Then
			Sections.Insert(Rule.Section, True);
		EndIf;
	EndDo;
	Numbers = New Map;
	Number = 0;
	Selection = References(Meta.FullName());
	BeginTransaction();
	Try
		While Selection.Next() Do
			Number = Number + 1;
			Object = Selection.Ref.GetObject();
			If Object = Undefined Then
				Continue;
			EndIf;
			Changed = Apply(Object, Object, Rules, "", Number, Numbers);
			For Each Section In Sections Do
				Table = Object[Section.Key];
				If TypeOf(Table) = Type("Undefined") Or Table = Null Then
					Continue; // a group of a catalog may have no such section
				EndIf;
				For Each Row In Table Do
					// A line belongs to its object, so it carries the number of the object.
					Changed = Apply(Row, Object, Rules, Section.Key, Number, Numbers) Or Changed;
				EndDo;
			EndDo;
			If Changed Then
				WriteQuietly(Object);
				Result.Changed = Result.Changed + 1;
			EndIf;
			If Result.Control = Undefined Then
				Result.Control = Control(Name, Object, Rules);
			EndIf;
			If Number % BatchSize() = 0 Then
				CommitTransaction();
				BeginTransaction();
			EndIf;
		EndDo;
		CommitTransaction();
	Except
		RollbackTransaction();
		Raise;
	EndTry;
EndProcedure

Function Same(Item)
	Meta = Metadata.FindByFullName(Item.object);
	If Meta = Undefined Then
		Return False;
	EndIf;
	Kind = Left(Item.object, StrFind(Item.object, ".") - 1);
	If Field(Meta, Kind, "", Item.field) = Undefined Then
		Return False;
	EndIf;
	Query = New Query("SELECT Source." + Item.field + " AS Value FROM " + Meta.FullName()
		+ " AS Source WHERE Source.Ref = &Ref");
	Query.SetParameter("Ref", XMLValue(Meta.StandardAttributes.Ref.Type.Types()[0], Item.ref));
	Selection = Query.Execute().Select();
	Return Selection.Next() And Selection.Value = Item.value;
EndFunction

// A predefined item has the same text in every infobase, so it would show nothing.
Function Example(Object, Name)
	Meta = Metadata.FindByFullName(Object);
	If Meta = Undefined Or Not IsReference(Meta) Then
		Return Undefined;
	EndIf;
	Kind = Left(Object, StrFind(Object, ".") - 1);
	If Field(Meta, Kind, "", Name) = Undefined Then
		Return Undefined;
	EndIf;
	Query = New Query("SELECT TOP 1 Source.Ref AS Ref, Source." + Name + " AS Value FROM " + Meta.FullName()
		+ " AS Source WHERE CAST(Source." + Name + " AS STRING(100)) <> """""
		+ ?(Kind = "Catalog", " AND NOT Source.Predefined", "") + " ORDER BY Source.Ref");
	Selection = Query.Execute().Select();
	If Not Selection.Next() Or TypeOf(Selection.Value) <> Type("String") Then
		Return Undefined;
	EndIf;
	Return New Structure("object, ref, field, value", Object, String(Selection.Ref.UUID()), Name, Selection.Value);
EndFunction

// One reference with its new text: it shows later whether the infobase is still the anonymized one.
Function Control(Name, Object, Rules)
	For Each Rule In Rules Do
		If Rule.Action <> "template" Or Rule.Section <> "" Then
			Continue;
		EndIf;
		Value = Object[Rule.Name];
		If TypeOf(Value) = Type("String") And Not IsBlankString(Value) Then
			Return New Structure("object, ref, field, value", Name, String(Object.Ref.UUID()), Rule.Name, Value);
		EndIf;
	EndDo;
	Return Undefined;
EndFunction

Procedure ChangeRegister(Meta, Rules, Result)
	Set = Manager(Meta).CreateRecordSet();
	If Rules[0].Action = "delete" Then
		Set.Read();
		Result.Changed = Set.Count();
		Set.Clear();
		WriteQuietly(Set);
		Return;
	EndIf;
	KeyChanges = False;
	For Each Rule In Rules Do
		KeyChanges = KeyChanges Or Rule.Dimension;
	EndDo;
	Set.Read();
	Numbers = New Map;
	Number = 0;
	Changed = 0;
	Keys = New Map;
	Repeated = New Array;
	For Each Record In Set Do
		Number = Number + 1;
		If Apply(Record, Record, Rules, "", Number, Numbers) Then
			Changed = Changed + 1;
		EndIf;
		If KeyChanges Then
			RecordKey = RecordKey(Meta, Record);
			If Keys[RecordKey] = Undefined Then
				Keys.Insert(RecordKey, True);
			Else
				Repeated.Add(Record);
			EndIf;
		EndIf;
	EndDo;
	For Each Record In Repeated Do
		Set.Delete(Record);
	EndDo;
	If Changed > 0 Then
		WriteQuietly(Set);
	EndIf;
	Result.Changed = Changed;
	Result.Merged = Repeated.Count();
EndProcedure

Function RecordKey(Meta, Record)
	Values = New Array;
	If Meta.InformationRegisterPeriodicity
		<> Metadata.ObjectProperties.InformationRegisterPeriodicity.Nonperiodical Then
		Values.Add(Record.Period);
	EndIf;
	For Each Dimension In Meta.Dimensions Do
		Values.Add(Record[Dimension.Name]);
	EndDo;
	Return ValueToStringInternal(Values);
EndFunction

Procedure ChangeByRecorder(Meta, Rules, Result)
	Query = New Query("SELECT DISTINCT T.Recorder AS Recorder FROM " + Meta.FullName() + " AS T");
	Selection = Query.Execute().Select();
	Numbers = New Map;
	Number = 0;
	Sets = 0;
	BeginTransaction();
	Try
		While Selection.Next() Do
			Set = Manager(Meta).CreateRecordSet();
			Set.Filter.Recorder.Set(Selection.Recorder);
			Set.Read();
			Changed = 0;
			For Each Record In Set Do
				Number = Number + 1;
				If Apply(Record, Record, Rules, "", Number, Numbers) Then
					Changed = Changed + 1;
				EndIf;
			EndDo;
			If Changed > 0 Then
				WriteQuietly(Set);
				Result.Changed = Result.Changed + Changed;
			EndIf;
			Sets = Sets + 1;
			If Sets % BatchSize() = 0 Then
				CommitTransaction();
				BeginTransaction();
			EndIf;
		EndDo;
		CommitTransaction();
	Except
		RollbackTransaction();
		Raise;
	EndTry;
EndProcedure

Procedure ClearExchange()
	For Each Plan In Metadata.ExchangePlans Do
		Selection = References(Plan.FullName());
		While Selection.Next() Do
			If Selection.Ref <> ExchangePlans[Plan.Name].ThisNode() Then
				ExchangePlans.DeleteChangeRecords(Selection.Ref);
			EndIf;
		EndDo;
	EndDo;
EndProcedure

#EndRegion

#EndRegion
