import test from 'node:test';
import assert from 'node:assert/strict';
import {
  extractAspNetPostBack,
  hasSelectableDropdownOptions,
  isKhasraOrRecordSelectField,
  normalizeSelectOptionValue,
  resolveSelectPostBackEvent,
} from './aspNetForm';

test('extractAspNetPostBack parses direct __doPostBack with single quotes', () => {
  const res = extractAspNetPostBack(
    "javascript:__doPostBack('ctl00$ContentPlaceHolder1$ddlKhewat','')",
  );
  assert.deepEqual(res, {
    triggersPostBack: true,
    postBackTarget: 'ctl00$ContentPlaceHolder1$ddlKhewat',
    postBackArgument: '',
  });
});

test('extractAspNetPostBack parses ASP.NET setTimeout escaped __doPostBack', () => {
  const res = extractAspNetPostBack(
    "javascript:setTimeout('__doPostBack(\\'ctl00$ContentPlaceHolder1$ddlKhasra\\',\\'1\\')', 0)",
  );
  assert.deepEqual(res, {
    triggersPostBack: true,
    postBackTarget: 'ctl00$ContentPlaceHolder1$ddlKhasra',
    postBackArgument: '1',
  });
});

test('extractAspNetPostBack parses WebForm_DoPostBackWithOptions', () => {
  const res = extractAspNetPostBack(
    'javascript:WebForm_DoPostBackWithOptions(new WebForm_PostBackOptions("ctl00$ContentPlaceHolder1$rdoKhasra", "", true, "", "", false, true))',
  );
  assert.deepEqual(res, {
    triggersPostBack: true,
    postBackTarget: 'ctl00$ContentPlaceHolder1$rdoKhasra',
    postBackArgument: '',
  });
});

test('extractAspNetPostBack returns false for plain handlers', () => {
  assert.deepEqual(extractAspNetPostBack('validateField(this)'), {
    triggersPostBack: false,
    postBackTarget: '',
    postBackArgument: '',
  });
  assert.deepEqual(extractAspNetPostBack(''), {
    triggersPostBack: false,
    postBackTarget: '',
    postBackArgument: '',
  });
});

test('normalizeSelectOptionValue falls back to label when value attr is absent', () => {
  assert.equal(normalizeSelectOptionValue(undefined, ' 12//3 '), '12//3');
  assert.equal(normalizeSelectOptionValue(null, '45/1'), '45/1');
  assert.equal(normalizeSelectOptionValue('', 'Select Khasra'), '');
  assert.equal(normalizeSelectOptionValue('108', '108 (10 Kanal)'), '108');
});

test('isKhasraOrRecordSelectField recognizes Khasra, Khatra, Murabba, Khewat, and Hindi labels', () => {
  assert.equal(
    isKhasraOrRecordSelectField({ label: 'Khasra No.', id: 'ddlKhasra', name: 'ctl00$ddlKhasra' }),
    true,
  );
  assert.equal(
    isKhasraOrRecordSelectField({ label: 'Select Khatra', id: 'sel1', name: 'sel1' }),
    true,
  );
  assert.equal(
    isKhasraOrRecordSelectField({ label: 'खसरा नंबर', id: 'ddlK', name: 'ddlK' }),
    true,
  );
  assert.equal(
    isKhasraOrRecordSelectField({ label: 'District', id: 'ddlDist', name: 'ctl00$ddlDist' }),
    false,
  );
});

test('hasSelectableDropdownOptions distinguishes placeholders from real options', () => {
  assert.equal(hasSelectableDropdownOptions([]), false);
  assert.equal(
    hasSelectableDropdownOptions([{ value: '-1', label: 'Select Khasra', selected: true }]),
    false,
  );
  assert.equal(
    hasSelectableDropdownOptions([
      { value: '-1', label: 'Select Khasra', selected: true },
      { value: '12//1', label: '12//1', selected: false },
    ]),
    true,
  );
});

test('resolveSelectPostBackEvent prefers parsed target over field name', () => {
  assert.deepEqual(
    resolveSelectPostBackEvent({
      name: 'ctl00$ddlFallback',
      postBackTarget: 'ctl00$ContentPlaceHolder1$ddlKhasra',
      postBackArgument: 'load',
    }),
    { eventTarget: 'ctl00$ContentPlaceHolder1$ddlKhasra', eventArgument: 'load' },
  );
  assert.deepEqual(
    resolveSelectPostBackEvent({ name: 'ctl00$ddlFallback' }),
    { eventTarget: 'ctl00$ddlFallback', eventArgument: '' },
  );
});
